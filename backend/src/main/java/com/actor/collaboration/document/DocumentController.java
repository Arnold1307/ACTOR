package com.actor.collaboration.document;

import com.actor.shared.service.FileStorageService;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teams/{teamId}/documents")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @GetMapping
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public List<DocumentDto> getAll(@PathVariable UUID teamId, Authentication auth) {
        return documentService.getAll(teamId, (UUID) auth.getPrincipal());
    }

    @GetMapping("/count")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public long getCount(@PathVariable UUID teamId) {
        return documentService.getCount(teamId);
    }

    @GetMapping("/{documentId}")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public DocumentDto getById(@PathVariable UUID teamId, @PathVariable UUID documentId, Authentication auth) {
        return documentService.getById(teamId, documentId, (UUID) auth.getPrincipal());
    }

    /**
     * Lädt die Datei eines Dokuments. Ersetzt den direkten /uploads-Link, der ohne
     * Rechteprüfung erreichbar war. Sichtbarkeit wird wie bei getById geprüft.
     */
    @GetMapping("/{documentId}/file")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public ResponseEntity<Resource> downloadFile(@PathVariable UUID teamId, @PathVariable UUID documentId,
                                                 Authentication auth) throws MalformedURLException {
        Path path = documentService.resolveFile(teamId, documentId, (UUID) auth.getPrincipal());
        Resource resource = new UrlResource(path.toUri());
        if (!resource.exists() || !resource.isReadable()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(FileStorageService.contentTypeFor(path.getFileName().toString()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "private, no-cache")
                .body(resource);
    }

    /** Resolve a wiki-link name to a document. Returns 404 if not found. */
    @GetMapping("/resolve")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public DocumentDto resolveByTitle(
            @PathVariable UUID teamId,
            @RequestParam("name") String name,
            Authentication auth) {
        return documentService.resolveByTitle(teamId, name, (UUID) auth.getPrincipal())
                .orElseThrow(() -> new com.actor.shared.exception.ResourceNotFoundException(
                        "No document found with title: " + name));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public DocumentDto createText(@PathVariable UUID teamId,
                                   @Valid @RequestBody CreateDocumentRequest req,
                                   Authentication auth) {
        return documentService.createText(teamId, (UUID) auth.getPrincipal(), req);
    }

    @PostMapping("/upload")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public DocumentDto uploadFile(@PathVariable UUID teamId,
                                   @RequestParam("title") String title,
                                   @RequestParam(value = "scope", defaultValue = "TEAM") String scope,
                                   @RequestParam(value = "groupName", required = false) String groupName,
                                   @RequestParam(value = "folderPath", required = false) String folderPath,
                                   @RequestParam("file") MultipartFile file,
                                   Authentication auth) throws IOException {
        return documentService.uploadFile(teamId, (UUID) auth.getPrincipal(), title, scope, groupName, folderPath, file);
    }

    @PutMapping("/{documentId}")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public DocumentDto update(@PathVariable UUID teamId,
                               @PathVariable UUID documentId,
                               @Valid @RequestBody UpdateDocumentRequest req,
                               Authentication auth) {
        return documentService.update(teamId, documentId, (UUID) auth.getPrincipal(), req);
    }

    @PostMapping("/{documentId}/close")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public DocumentDto closeRetro(@PathVariable UUID teamId, @PathVariable UUID documentId, Authentication auth) {
        return documentService.closeRetroDocument(teamId, documentId, (UUID) auth.getPrincipal());
    }

    @DeleteMapping("/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public void delete(@PathVariable UUID teamId, @PathVariable UUID documentId, Authentication auth) {
        documentService.delete(teamId, documentId, (UUID) auth.getPrincipal());
    }
}
