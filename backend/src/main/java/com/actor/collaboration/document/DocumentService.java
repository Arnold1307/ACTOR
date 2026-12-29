package com.actor.collaboration.document;

import com.actor.team.Team;
import com.actor.identity.user.User;
import com.actor.identity.user.UserRole;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.exception.UnauthorizedException;
import com.actor.team.TeamRepository;
import com.actor.identity.user.UserRepository;
import com.actor.shared.service.FileStorageService;
import com.actor.integration.rag.EmbeddingDocumentRepository;
import com.actor.integration.rag.RagIndexingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class DocumentService {

    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);

    private final DocumentRepository documentRepository;
    private final DocumentLinkRepository documentLinkRepository;
    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;
    private final RagIndexingService ragIndexingService;
    private final EmbeddingDocumentRepository embeddingRepository;
    private final MarkdownProcessingService markdownProcessing;
    private final DoclingService doclingService;
    private final JdbcTemplate jdbcTemplate;

    public DocumentService(DocumentRepository documentRepository,
                           DocumentLinkRepository documentLinkRepository,
                           TeamRepository teamRepository,
                           UserRepository userRepository,
                           FileStorageService fileStorageService,
                           RagIndexingService ragIndexingService,
                           EmbeddingDocumentRepository embeddingRepository,
                           MarkdownProcessingService markdownProcessing,
                           DoclingService doclingService,
                           JdbcTemplate jdbcTemplate) {
        this.documentRepository = documentRepository;
        this.documentLinkRepository = documentLinkRepository;
        this.teamRepository = teamRepository;
        this.userRepository = userRepository;
        this.fileStorageService = fileStorageService;
        this.ragIndexingService = ragIndexingService;
        this.embeddingRepository = embeddingRepository;
        this.markdownProcessing = markdownProcessing;
        this.doclingService = doclingService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public List<DocumentDto> getAll(UUID teamId, UUID userId) {
        List<Document> docs = documentRepository.findVisibleByTeam(teamId, userId);
        if (docs.isEmpty()) return List.of();

        List<UUID> docIds = docs.stream().map(Document::getId).toList();
        Map<UUID, Long> linkCounts = documentLinkRepository.countBySourceDocIds(docIds)
            .stream()
            .collect(Collectors.toMap(r -> (UUID) r[0], r -> (Long) r[1]));

        return docs.stream()
            .map(d -> toDtoPreview(d, linkCounts.getOrDefault(d.getId(), 0L).intValue()))
            .toList();
    }

    @Transactional(readOnly = true)
    public DocumentDto getById(UUID teamId, UUID documentId, UUID userId) {
        Document doc = findVisible(teamId, documentId, userId);
        return toDto(doc);
    }

    /** Liefert den Pfad der gespeicherten Datei, sofern der Nutzer das Dokument sehen darf. */
    @Transactional(readOnly = true)
    public Path resolveFile(UUID teamId, UUID documentId, UUID userId) {
        Document doc = findVisible(teamId, documentId, userId);
        String url = doc.getFileUrl();
        if (url == null || url.isBlank()) {
            throw new ResourceNotFoundException("Dokument hat keine Datei");
        }
        String filename = url.substring(url.lastIndexOf('/') + 1);
        return fileStorageService.resolve(filename);
    }

    @Transactional(readOnly = true)
    public long getCount(UUID teamId) {
        return documentRepository.countByTeamId(teamId);
    }

    @Transactional(readOnly = true)
    public Optional<DocumentDto> resolveByTitle(UUID teamId, String title, UUID userId) {
        List<Document> matches = documentRepository.findByTitleIgnoreCaseAndTeamId(teamId, title, userId);
        return matches.isEmpty() ? Optional.empty() : Optional.of(toDtoPreview(matches.get(0), 0));
    }

    @Transactional
    public DocumentDto createText(UUID teamId, UUID userId, CreateDocumentRequest req) {
        User user = loadUser(userId);
        DocumentScope scope = req.scope() != null ? req.scope() : DocumentScope.TEAM;
        requireScopePermission(scope, user, teamId);

        String content = resolveWikiLinks(req.content(), teamId, null);

        Document doc = buildBase(teamId, user);
        doc.setTitle(req.title());
        doc.setContent(content);
        doc.setSourceType(DocumentSourceType.TEXT);
        doc.setScope(scope);
        doc.setGroupName(req.groupName());
        doc.setFolderPath(req.folderPath());
        Document saved = documentRepository.save(doc);

        updateDocumentLinks(saved.getId(), content, teamId);

        List<ContentChunk> chunks = markdownProcessing.toChunks(content);
        ragIndexingService.indexDocumentChunksAsync(saved.getId(), chunks, teamId);

        return toDto(saved);
    }

    @Transactional
    public DocumentDto uploadFile(UUID teamId, UUID userId, String title, String scopeParam,
                                   String groupName, String folderPath, MultipartFile file) throws IOException {
        User user = loadUser(userId);
        DocumentScope scope = parseScope(scopeParam);
        requireScopePermission(scope, user, teamId);

        String url = fileStorageService.storeDocument(file, "doc");

        byte[] bytes = file.getBytes();
        String originalFilename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "document";
        String extractedContent = extractContent(bytes, originalFilename, file.getContentType());

        Document doc = buildBase(teamId, user);
        doc.setTitle(title);
        doc.setFileUrl(url);
        doc.setContent(extractedContent);
        doc.setSourceType(DocumentSourceType.FILE);
        doc.setScope(scope);
        doc.setGroupName(groupName);
        doc.setFolderPath(folderPath);
        Document saved = documentRepository.save(doc);

        if (extractedContent != null && !extractedContent.isBlank()) {
            updateDocumentLinks(saved.getId(), extractedContent, teamId);
            List<ContentChunk> chunks = markdownProcessing.toChunks(extractedContent);
            ragIndexingService.indexDocumentChunksAsync(saved.getId(), chunks, teamId);
        } else {
            ragIndexingService.indexDocumentAsync(saved.getId(), title, teamId);
        }

        return toDto(saved);
    }

    @Transactional
    public DocumentDto update(UUID teamId, UUID documentId, UUID userId, UpdateDocumentRequest req) {
        Document doc = findVisible(teamId, documentId, userId);
        requireEditPermission(doc, loadUser(userId));

        doc.setTitle(req.title());
        doc.setFolderPath(req.folderPath());

        if (req.content() != null) {
            if (doc.getSourceType() == DocumentSourceType.FILE) {
                // Allow editing extracted content of FILE documents (cleanup of conversion artifacts)
                doc.setContent(req.content());
            } else {
                String content = resolveWikiLinks(req.content(), teamId, documentId);
                doc.setContent(content);
                Document saved = documentRepository.save(doc);
                updateDocumentLinks(saved.getId(), content, teamId);
                List<ContentChunk> chunks = markdownProcessing.toChunks(content);
                ragIndexingService.reindexDocumentChunksAsync(saved.getId(), chunks, teamId);
                return toDto(saved);
            }
        }

        Document saved = documentRepository.save(doc);
        return toDto(saved);
    }

    @Transactional
    public void delete(UUID teamId, UUID documentId, UUID userId) {
        Document doc = findVisible(teamId, documentId, userId);
        requireEditPermission(doc, loadUser(userId));
        String fileUrl = doc.getFileUrl();
        embeddingRepository.deleteBySourceId(documentId);
        documentRepository.delete(doc);
        if (fileUrl != null && !fileUrl.isBlank()) {
            Runnable deleteFile = () -> fileStorageService.deleteDocument(fileUrl);
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        deleteFile.run();
                    }
                });
            } else {
                deleteFile.run();
            }
        }
    }

    // ── private helpers ──────────────────────────────────────────────────────

    private String extractContent(byte[] bytes, String filename, String contentType) {
        var doclingResult = doclingService.convertToMarkdown(bytes, filename);
        if (doclingResult.isPresent()) {
            log.info("Docling converted '{}' to Markdown ({} chars)", filename, doclingResult.get().length());
            return doclingResult.get();
        }
        boolean isText = contentType != null && contentType.contains("text");
        boolean isMd = filename.endsWith(".md") || filename.endsWith(".markdown");
        if (isText || isMd) {
            return new String(bytes, StandardCharsets.UTF_8);
        }
        return null;
    }

    private String resolveWikiLinks(String content, UUID teamId, UUID excludeDocId) {
        if (content == null) return null;
        List<String> titles = markdownProcessing.extractWikiLinkTitles(content);
        if (titles.isEmpty()) return content;

        Map<String, UUID> titleToId = documentRepository.findAllByTeamId(teamId)
            .stream()
            .filter(d -> excludeDocId == null || !d.getId().equals(excludeDocId))
            .collect(Collectors.toMap(
                d -> d.getTitle().toLowerCase(),
                Document::getId,
                (a, b) -> a
            ));

        return markdownProcessing.resolveWikiLinks(content, titleToId);
    }

    private void updateDocumentLinks(UUID docId, String content, UUID teamId) {
        documentLinkRepository.deleteBySourceDocId(docId);
        if (content == null) return;

        List<UUID> targetIds = markdownProcessing.extractDocLinks(content);
        if (targetIds.isEmpty()) return;

        Document source = documentRepository.findById(docId).orElse(null);
        if (source == null) return;

        for (UUID targetId : targetIds) {
            documentRepository.findById(targetId).ifPresent(target -> {
                if (target.getTeam().getId().equals(teamId)) {
                    documentLinkRepository.save(new DocumentLink(source, target, null));
                }
            });
        }
    }

    private void requireScopePermission(DocumentScope scope, User user, UUID teamId) {
        if (scope == DocumentScope.PERSONAL) return;
        if (user.getRole() == UserRole.ADMIN) return;

        Map<String, Object> perms = jdbcTemplate.queryForMap(
                "SELECT can_upload_company, can_upload_team, can_upload_group " +
                "FROM user_team_membership WHERE team_id = ? AND user_id = ?",
                teamId, user.getId()
        );
        switch (scope) {
            case COMPANY -> {
                if (!(Boolean) perms.get("can_upload_company"))
                    throw new UnauthorizedException("Keine Berechtigung für Unternehmens-Dokumente");
            }
            case TEAM -> {
                if (user.getRole() == UserRole.TEAM_ADMIN) return;
                if (!(Boolean) perms.get("can_upload_team"))
                    throw new UnauthorizedException("Keine Berechtigung für Team-Dokumente");
            }
            case GROUP -> {
                if (!(Boolean) perms.get("can_upload_group"))
                    throw new UnauthorizedException("Keine Berechtigung für Gruppen-Dokumente");
            }
        }
    }

    private void requireEditPermission(Document doc, User user) {
        if (doc.isRetro()) {
            if (doc.isRetroClosed()) throw new UnauthorizedException("Retrospektive ist geschlossen");
            return; // all team members may edit open retro documents
        }
        boolean isAdmin = user.getRole() == UserRole.ADMIN || user.getRole() == UserRole.TEAM_ADMIN;
        boolean isOwner = doc.getCreatedBy() != null && doc.getCreatedBy().getId().equals(user.getId());
        if (doc.getScope() == DocumentScope.PERSONAL && !isOwner) {
            throw new UnauthorizedException("You can only edit your own personal documents");
        }
        if (isAdmin || isOwner) return;
        if (doc.getScope() == DocumentScope.TEAM) {
            try {
                String teamRole = jdbcTemplate.queryForObject(
                        "SELECT team_role FROM user_team_membership WHERE team_id = ? AND user_id = ?",
                        String.class, doc.getTeam().getId(), user.getId());
                if ("PRODUCT_OWNER".equals(teamRole)) return;
            } catch (Exception ignored) {}
        }
        throw new UnauthorizedException("Permission denied");
    }

    @Transactional
    public DocumentDto createRetroText(UUID teamId, String title, String content) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
        Document doc = new Document();
        doc.setTeam(team);
        doc.setCreatedBy(null);
        doc.setTitle(title);
        doc.setContent(content);
        doc.setSourceType(DocumentSourceType.TEXT);
        doc.setScope(DocumentScope.TEAM);
        doc.setRetro(true);
        doc.setRetroClosed(false);
        Document saved = documentRepository.save(doc);
        List<ContentChunk> chunks = markdownProcessing.toChunks(content);
        ragIndexingService.indexDocumentChunksAsync(saved.getId(), chunks, teamId);
        return toDto(saved);
    }

    @Transactional
    public DocumentDto closeRetroDocument(UUID teamId, UUID documentId, UUID userId) {
        Document doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found"));
        if (!doc.getTeam().getId().equals(teamId))
            throw new ResourceNotFoundException("Document not found");
        if (!doc.isRetro())
            throw new IllegalArgumentException("Nicht ein Retro-Dokument");

        User user = loadUser(userId);
        boolean isAdmin = user.getRole() == UserRole.ADMIN || user.getRole() == UserRole.TEAM_ADMIN;
        if (!isAdmin) {
            String teamRole = jdbcTemplate.queryForObject(
                    "SELECT team_role FROM user_team_membership WHERE team_id = ? AND user_id = ?",
                    String.class, teamId, userId);
            if (!"PRODUCT_OWNER".equals(teamRole))
                throw new UnauthorizedException("Nur Product Owner oder Team-Admin kann die Retro schließen");
        }
        doc.setRetroClosed(true);
        return toDto(documentRepository.save(doc));
    }

    private Document findVisible(UUID teamId, UUID documentId, UUID userId) {
        Document doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found"));
        if (!doc.getTeam().getId().equals(teamId)) throw new ResourceNotFoundException("Document not found");
        if (doc.getScope() == DocumentScope.PERSONAL
                && (doc.getCreatedBy() == null || !doc.getCreatedBy().getId().equals(userId))) {
            throw new ResourceNotFoundException("Document not found");
        }
        return doc;
    }

    private Document buildBase(UUID teamId, User user) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
        Document doc = new Document();
        doc.setTeam(team);
        doc.setCreatedBy(user);
        return doc;
    }

    private User loadUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private DocumentScope parseScope(String scopeParam) {
        if (scopeParam == null || scopeParam.isBlank()) return DocumentScope.TEAM;
        try { return DocumentScope.valueOf(scopeParam.toUpperCase()); }
        catch (IllegalArgumentException e) { return DocumentScope.TEAM; }
    }

    DocumentDto toDtoPreview(Document d, int outgoingLinkCount) {
        String preview = d.getContent() != null && d.getContent().length() > 200
                ? d.getContent().substring(0, 200) : d.getContent();
        return new DocumentDto(
                d.getId(), d.getTeam().getId(),
                d.getCreatedBy() != null ? d.getCreatedBy().getId() : null,
                d.getCreatedBy() != null ? d.getCreatedBy().getUsername() : null,
                d.getTitle(), preview, d.getFileUrl(),
                d.getSourceType(), d.getScope(), d.getGroupName(), d.getFolderPath(),
                d.getCreatedAt(), d.getUpdatedAt(),
                outgoingLinkCount, List.of(), List.of(),
                d.isRetro(), d.isRetroClosed());
    }

    DocumentDto toDto(Document d) {
        List<DocumentLinkDto> linksTo = documentLinkRepository.findBySourceDocId(d.getId())
            .stream()
            .map(l -> new DocumentLinkDto(l.getTargetDoc().getId(), l.getTargetDoc().getTitle()))
            .toList();

        List<DocumentLinkDto> linkedFrom = documentLinkRepository.findByTargetDocId(d.getId())
            .stream()
            .map(l -> new DocumentLinkDto(l.getSourceDoc().getId(), l.getSourceDoc().getTitle()))
            .toList();

        return new DocumentDto(
                d.getId(), d.getTeam().getId(),
                d.getCreatedBy() != null ? d.getCreatedBy().getId() : null,
                d.getCreatedBy() != null ? d.getCreatedBy().getUsername() : null,
                d.getTitle(), d.getContent(), d.getFileUrl(),
                d.getSourceType(), d.getScope(), d.getGroupName(), d.getFolderPath(),
                d.getCreatedAt(), d.getUpdatedAt(),
                linksTo.size(), linksTo, linkedFrom,
                d.isRetro(), d.isRetroClosed());
    }
}
