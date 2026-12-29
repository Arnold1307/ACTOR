package com.actor.work.agent;

import com.actor.collaboration.document.Document;
import com.actor.collaboration.document.DocumentRepository;
import com.actor.work.task.Task;
import com.actor.work.task.CoderActionRequest;
import com.actor.work.task.CoderActionResultDto;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.service.EncryptionService;
import com.actor.llm.LlmClient;
import com.actor.llm.PromptBuilder;
import com.actor.integration.rag.RagContextBuilder;
import com.actor.work.task.TaskRepository;
import com.actor.integration.vcs.VcsClient;
import com.actor.integration.vcs.VcsClientFactory;
import com.actor.integration.vcs.VcsConnection;
import com.actor.integration.vcs.VcsConnectionRepository;
import com.actor.identity.user.UserService;
import com.actor.shared.config.AnthropicConfig;
import com.actor.integration.vcs.FileContent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class CoderAgentService {

    private static final Logger log = LoggerFactory.getLogger(CoderAgentService.class);
    private static final Pattern CODE_BLOCK = Pattern.compile("```(\\w*):?(\\S*)\\n(.*?)```", Pattern.DOTALL);
    private static final int MAX_DOC_CHARS = 3000;

    private final TaskRepository taskRepository;
    private final AgentRepository agentRepository;
    private final VcsConnectionRepository vcsConnectionRepository;
    private final VcsClientFactory vcsClientFactory;
    private final EncryptionService encryptionService;
    private final DocumentRepository documentRepository;
    private final LlmClient llmClient;
    private final PromptBuilder promptBuilder;
    private final RagContextBuilder ragContextBuilder;
    private final UserService userService;
    private final TaskAgentResultService agentResultService;
    private final AnthropicConfig llmConfig;

    public CoderAgentService(TaskRepository taskRepository,
                             AgentRepository agentRepository,
                             VcsConnectionRepository vcsConnectionRepository,
                             VcsClientFactory vcsClientFactory,
                             EncryptionService encryptionService,
                             DocumentRepository documentRepository,
                             LlmClient llmClient,
                             PromptBuilder promptBuilder,
                             RagContextBuilder ragContextBuilder,
                             UserService userService,
                             TaskAgentResultService agentResultService,
                             AnthropicConfig llmConfig) {
        this.taskRepository = taskRepository;
        this.agentRepository = agentRepository;
        this.vcsConnectionRepository = vcsConnectionRepository;
        this.vcsClientFactory = vcsClientFactory;
        this.encryptionService = encryptionService;
        this.documentRepository = documentRepository;
        this.llmClient = llmClient;
        this.promptBuilder = promptBuilder;
        this.ragContextBuilder = ragContextBuilder;
        this.userService = userService;
        this.agentResultService = agentResultService;
        this.llmConfig = llmConfig;
    }

    @Transactional
    public CoderActionResultDto executeCoderAction(UUID taskId, CoderActionRequest request, UUID userId) {
        log.info("Coder-Agent gestartet: taskId={} userId={}", taskId, userId);

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));

        boolean designApproved = task.isDesignApproved() ||
                agentResultService.getForTaskAndRole(taskId, AgentRole.ARCHITECT) != null;
        if (!designApproved) {
            throw new IllegalStateException("Design-Freigabe erforderlich: Vor dem Coder-Agenten muss eine Architektur-/Design-Freigabe (AgentRole.ARCHITECT) vorliegen.");
        }

        Agent coderAgent = agentRepository.findByRole(AgentRole.CODER)
                .orElseThrow(() -> {
                    log.error("Kein CODER-Agent konfiguriert");
                    return new ResourceNotFoundException("No CODER agent configured");
                });

        String projectPath = request.projectPath();
        if (projectPath == null || projectPath.isBlank()) {
            log.error("Coder-Agent fehlgeschlagen: kein Projektpfad gesetzt (taskId={})", taskId);
            throw new IllegalStateException(
                    "Kein Projektpfad gesetzt. Bitte zuerst unter Einstellungen → Connectivity einen lokalen Projektordner auswählen.");
        }
        log.debug("Projektpfad: {}", projectPath);

        UUID teamId = resolveTeamId(task);
        VcsConnection vcsConn = resolveVcsConnection(request, teamId, userId);
        log.debug("VCS-Verbindung gefunden: provider={} repo={}", vcsConn.getProvider(), vcsConn.getRepoUrl());

        String token = encryptionService.decrypt(vcsConn.getAccessToken());
        VcsClient vcsClient = vcsClientFactory.getClient(vcsConn.getProvider(), token);
        if (!vcsClient.testConnection(vcsConn.getRepoUrl(), token)) {
            log.error("Coder-Agent fehlgeschlagen: VCS-Verbindungstest fehlgeschlagen (provider={} repo={} taskId={})",
                    vcsConn.getProvider(), vcsConn.getRepoUrl(), taskId);
            throw new IllegalStateException(
                    "VCS-Verbindung fehlgeschlagen (" + vcsConn.getProvider() + "). Bitte Access-Token prüfen.");
        }

        String ragContext = teamId != null
                ? ragContextBuilder.retrieveContext(task.getDescription(), teamId, 5) : "";

        String docContext = buildDocumentContext(request.documentIds());

        String systemPrompt = promptBuilder.buildSystemPrompt(coderAgent.getSystemPrompt(), ragContext);
        String userPrompt = promptBuilder.buildCoderPrompt(
                task.getTitle(), task.getDescription(),
                request.message(), docContext, projectPath);

        String apiKey = userService.getLlmApiKey(userId);
        if ((apiKey == null || apiKey.isBlank()) && (llmConfig == null || !llmConfig.isGateway())) {
            log.error("Coder-Agent fehlgeschlagen: kein LLM-API-Key für userId={}", userId);
            throw new IllegalStateException("Kein LLM-API-Key konfiguriert. Bitte unter Einstellungen einen API-Key hinterlegen.");
        }

        String userModel = userService.getLlmModel(userId);
        String effectiveModel = (coderAgent.getModel() != null && !coderAgent.getModel().isBlank())
                ? coderAgent.getModel() : userModel;
        log.info("LLM-Aufruf: model={} taskId={}", effectiveModel, taskId);

        String llmResponse;
        try {
            llmResponse = llmClient.chat(apiKey, effectiveModel, systemPrompt, userPrompt);
        } catch (Exception ex) {
            log.error("Coder-Agent fehlgeschlagen: LLM-Aufruf fehlgeschlagen (model={} taskId={}): {}",
                    effectiveModel, taskId, ex.getMessage(), ex);
            throw new IllegalStateException(
                    "LLM-Aufruf fehlgeschlagen (" + effectiveModel + "): " + ex.getMessage(), ex);
        }

        List<FileContent> files = parseCodeBlocks(llmResponse);
        log.info("Coder-Agent: {} Datei(en) aus LLM-Antwort geparst (taskId={})", files.size(), taskId);

        if (files.isEmpty()) {
            log.warn("Coder-Agent: keine Code-Blöcke in der LLM-Antwort gefunden (taskId={}). Antwort-Preview: {}",
                    taskId, llmResponse.length() > 300 ? llmResponse.substring(0, 300) + "…" : llmResponse);
        }

        List<Map<String, String>> fileEntries = files.stream()
                .map(f -> {
                    Map<String, String> entry = new LinkedHashMap<>();
                    entry.put("path", f.path());
                    entry.put("content", f.content());
                    entry.put("changeType", "MODIFIED");
                    return entry;
                })
                .toList();

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("status", "PENDING");
        metadata.put("model", effectiveModel);
        metadata.put("vcsProvider", vcsConn.getProvider().name());
        metadata.put("repoUrl", vcsConn.getRepoUrl());
        metadata.put("vcsConnectionId", vcsConn.getId().toString());
        metadata.put("branchName", null);
        metadata.put("branchUrl", null);
        metadata.put("prUrl", null);
        metadata.put("pushedAt", null);
        metadata.put("files", fileEntries);

        agentResultService.upsertWithMetadata(taskId, AgentRole.CODER, AgentResultType.CODE_DIFF, metadata);

        String message = files.size() + " Datei(en) generiert. Noch nicht gepusht.";
        log.info("Coder-Agent erfolgreich abgeschlossen: taskId={} files={}", taskId, files.size());
        return new CoderActionResultDto(null, null, message);
    }

    private VcsConnection resolveVcsConnection(CoderActionRequest request, UUID teamId, UUID userId) {
        if (request.vcsConnectionId() != null) {
            return vcsConnectionRepository.findById(request.vcsConnectionId())
                    .orElseThrow(() -> new ResourceNotFoundException("VCS connection not found"));
        }
        if (teamId != null && userId != null) {
            List<VcsConnection> conns = vcsConnectionRepository.findByTeamIdAndUserIdAndIsActiveTrue(teamId, userId);
            if (!conns.isEmpty()) return conns.get(0);
        }
        throw new IllegalStateException(
                "Kein Projekt konfiguriert. Bitte zuerst eine VCS-Verbindung unter Einstellungen einrichten.");
    }

    private UUID resolveTeamId(Task task) {
        if (task.getSprint() != null) return task.getSprint().getTeam().getId();
        if (task.getBacklog() != null) return task.getBacklog().getTeam().getId();
        return null;
    }

    private String buildDocumentContext(List<UUID> documentIds) {
        if (documentIds == null || documentIds.isEmpty()) return "";
        List<Document> docs = documentRepository.findAllByIdIn(documentIds);
        if (docs.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Document doc : docs) {
            String content = doc.getContent();
            if (content == null || content.isBlank()) continue;
            sb.append("### ").append(doc.getTitle()).append("\n");
            if (content.length() > MAX_DOC_CHARS) {
                sb.append(content, 0, MAX_DOC_CHARS).append("\n… [gekürzt]\n\n");
            } else {
                sb.append(content).append("\n\n");
            }
        }
        return sb.toString().trim();
    }

    private List<FileContent> parseCodeBlocks(String response) {
        List<FileContent> files = new ArrayList<>();
        Matcher matcher = CODE_BLOCK.matcher(response);
        while (matcher.find()) {
            String path = matcher.group(2);
            String content = matcher.group(3);
            if (path != null && !path.isBlank()) {
                files.add(new FileContent(path, content));
            }
        }
        return files;
    }
}
