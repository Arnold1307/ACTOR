package com.actor.work.agent;

import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.integration.vcs.FileContent;
import com.actor.integration.vcs.PushBranch;
import com.actor.integration.vcs.VcsClient;
import com.actor.integration.vcs.VcsClientFactory;
import com.actor.integration.vcs.VcsConnection;
import com.actor.integration.vcs.VcsConnectionRepository;
import com.actor.llm.LlmClient;
import com.actor.work.task.CommentAuthorType;
import com.actor.work.task.Task;
import com.actor.work.task.TaskRepository;
import com.actor.identity.user.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class KnowledgeBaseService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeBaseService.class);

    private static final String SYSTEM_PROMPT =
            "Du bist der AI Knowledge Base Agent im ACTOR-Pipeline. " +
            "Du erhältst den aktuellen Stand der Projektdokumentation sowie alle Agenten-Ergebnisse " +
            "und Kommentare der aktuellen Task. Ermittle, welche Dokumentationsdateien aktualisiert " +
            "werden müssen, und liefere den vollständig aktualisierten Inhalt jeder geänderten Datei.\n\n" +
            "Antworte AUSSCHLIESSLICH in folgendem JSON-Format:\n" +
            "{\n" +
            "  \"docFiles\": [\n" +
            "    {\n" +
            "      \"path\": \".claude/docs/usecases.md\",\n" +
            "      \"changeType\": \"MODIFIED\",\n" +
            "      \"newContent\": \"...vollständiger neuer Inhalt...\"\n" +
            "    }\n" +
            "  ]\n" +
            "}\n\n" +
            "Regeln:\n" +
            "- Aktualisiere nur Dateien mit echten inhaltlichen Änderungen.\n" +
            "- Erlaubte Pfade: .claude/docs/*.md, CLAUDE.md, backend/CLAUDE.md, frontend/CLAUDE.md, " +
            "  project.md, agents.md\n" +
            "- Behalte das bestehende Format und die Struktur der Dateien bei.\n" +
            "- Antworte immer auf Deutsch.";

    @Value("${actor.knowledge-base.docs-dir:.claude/docs}")
    private String docsDir;

    private static final List<String> ROOT_DOC_CANDIDATES =
            List.of("CLAUDE.md", "project.md", "agents.md", "agents.yml");
    private static final List<String> CLAUDE_SUBDIRS =
            List.of(".claude/docs", ".claude");

    private final TaskRepository taskRepository;
    private final AgentRepository agentRepository;
    private final TaskAgentResultRepository agentResultRepository;
    private final LlmClient llmClient;
    private final UserService userService;
    private final TaskAgentResultService agentResultService;
    private final ObjectMapper objectMapper;
    private final VcsConnectionRepository vcsConnectionRepository;
    private final VcsClientFactory vcsClientFactory;

    public KnowledgeBaseService(TaskRepository taskRepository,
                                AgentRepository agentRepository,
                                TaskAgentResultRepository agentResultRepository,
                                LlmClient llmClient,
                                UserService userService,
                                TaskAgentResultService agentResultService,
                                ObjectMapper objectMapper,
                                VcsConnectionRepository vcsConnectionRepository,
                                VcsClientFactory vcsClientFactory) {
        this.taskRepository = taskRepository;
        this.agentRepository = agentRepository;
        this.agentResultRepository = agentResultRepository;
        this.llmClient = llmClient;
        this.userService = userService;
        this.agentResultService = agentResultService;
        this.objectMapper = objectMapper;
        this.vcsConnectionRepository = vcsConnectionRepository;
        this.vcsClientFactory = vcsClientFactory;
    }

    @Transactional
    public KnowledgeBaseResultDto execute(UUID taskId, UUID userId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));

        Agent kbAgent = agentRepository.findByRole(AgentRole.AI_KNOWLEDGE_BASE)
                .orElseThrow(() -> new ResourceNotFoundException("No AI_KNOWLEDGE_BASE agent configured"));

        // Resolve VCS connection (optional — KB still works without VCS)
        VcsConnection vcs = findVcsConnection(task, userId);
        VcsClient vcsClient = vcs != null ? vcsClientFactory.getClient(vcs) : null;

        // Build prompt: existing project docs + task context
        String projectDocContext = vcsClient != null
                ? buildProjectDocContext(vcsClient, vcs) : "";
        String taskContext = buildTaskContext(task, agentResultRepository.findAllByTaskId(taskId));
        String userPrompt = projectDocContext.isBlank()
                ? taskContext
                : "# Bestehende Projektdokumentation\n\n" + projectDocContext + "\n\n---\n\n" + taskContext;

        String apiKey = userService.getLlmApiKey(userId);
        String model = (kbAgent.getModel() != null && !kbAgent.getModel().isBlank())
                ? kbAgent.getModel() : userService.getLlmModel(userId);

        String llmResponse = llmClient.chat(apiKey, model, SYSTEM_PROMPT, userPrompt);
        List<Map<String, String>> docFiles = parseDocFiles(llmResponse);

        // Determine target branch: prefer coder branch, else generate one
        String coderBranch = agentResultRepository.findByTaskIdAndAgentRole(taskId, AgentRole.CODER)
                .map(r -> (String) agentResultService.parseMetadata(r).get("branchName"))
                .orElse(null);
        String targetBranch = coderBranch != null && !coderBranch.isBlank()
                ? coderBranch : "actor/docs-" + taskId.toString().substring(0, 8);

        // Auto-push to VCS when connection is available
        String pushStatus = "PENDING";
        String pushedAt = null;
        if (vcsClient != null && !docFiles.isEmpty()) {
            pushStatus = autoPushDocs(vcsClient, vcs, targetBranch, docFiles, task, model);
            if ("PUSHED".equals(pushStatus)) pushedAt = Instant.now().toString();
        }

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("status", pushStatus);
        metadata.put("model", model);
        metadata.put("coderBranchName", targetBranch);
        metadata.put("pushedAt", pushedAt);
        if (pushedAt != null) {
            metadata.put("branchUrl", PushCodeService.buildBranchUrl(vcs.getProvider(), vcs.getRepoUrl(), targetBranch));
        }
        metadata.put("docFiles", docFiles);

        agentResultService.upsertWithMetadata(taskId, AgentRole.AI_KNOWLEDGE_BASE,
                AgentResultType.DOC_CHANGES, metadata);

        String firstPath = docFiles.isEmpty() ? docsDir : docFiles.get(0).getOrDefault("path", docsDir);
        return new KnowledgeBaseResultDto(firstPath, llmResponse);
    }

    private String autoPushDocs(VcsClient client, VcsConnection vcs, String branch,
                                List<Map<String, String>> docFiles, Task task,
                                String model) {
        List<FileContent> files = docFiles.stream()
                .filter(f -> !"DELETED".equals(f.get("changeType")))
                .map(f -> new FileContent(f.get("path"), f.get("newContent")))
                .toList();
        if (files.isEmpty()) return "PENDING";
        try {
            PushBranch.require(branch, client, vcs);
            try {
                client.createBranch(vcs.getRepoUrl(), branch, vcs.getDefaultBranch());
            } catch (Exception e) {
                log.debug("Branch {} may already exist: {}", branch, e.getMessage());
            }
            client.pushFiles(vcs.getRepoUrl(), branch, files, ChangeMessage.commit("docs", task, model));
            log.info("KB docs auto-pushed to branch {} for task {}", branch, task.getId());
            return "PUSHED";
        } catch (Exception e) {
            log.warn("Auto-push of KB docs failed for task {}: {}", task.getId(), e.getMessage());
            return "PENDING";
        }
    }

    private String buildProjectDocContext(VcsClient client, VcsConnection vcs) {
        String branch = vcs.getDefaultBranch();
        StringBuilder sb = new StringBuilder();

        for (String candidate : ROOT_DOC_CANDIDATES) {
            String content = client.readFile(vcs.getRepoUrl(), branch, candidate);
            if (content != null && !content.isBlank()) {
                sb.append("## ").append(candidate).append("\n\n").append(content).append("\n\n");
            }
        }

        for (String dir : CLAUDE_SUBDIRS) {
            List<String> filePaths = client.listFiles(vcs.getRepoUrl(), branch, dir);
            for (String path : filePaths) {
                if (!path.endsWith(".md")) continue;
                // Avoid re-reading root files already fetched above
                if (ROOT_DOC_CANDIDATES.contains(path)) continue;
                String content = client.readFile(vcs.getRepoUrl(), branch, path);
                if (content != null && !content.isBlank()) {
                    sb.append("## ").append(path).append("\n\n").append(content).append("\n\n");
                }
            }
        }

        return sb.toString();
    }

    private VcsConnection findVcsConnection(Task task, UUID userId) {
        UUID teamId = null;
        if (task.getSprint() != null) teamId = task.getSprint().getTeam().getId();
        else if (task.getBacklog() != null) teamId = task.getBacklog().getTeam().getId();
        if (teamId == null) return null;
        List<VcsConnection> conns = vcsConnectionRepository.findByTeamIdAndUserIdAndIsActiveTrue(teamId, userId);
        return conns.isEmpty() ? null : conns.get(0);
    }

    private List<Map<String, String>> parseDocFiles(String llmResponse) {
        List<Map<String, String>> result = new ArrayList<>();
        try {
            // Extract JSON from response (may be wrapped in markdown code block)
            String json = llmResponse.trim();
            int start = json.indexOf('{');
            int end = json.lastIndexOf('}');
            if (start >= 0 && end > start) {
                json = json.substring(start, end + 1);
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> parsed = objectMapper.readValue(json, Map.class);
            @SuppressWarnings("unchecked")
            List<Map<String, String>> files = (List<Map<String, String>>) parsed.get("docFiles");
            if (files != null) return files;
        } catch (Exception e) {
            log.warn("Could not parse KB agent JSON response, falling back to plain text: {}", e.getMessage());
            // Fallback: treat entire response as content for a new KB file
            Map<String, String> fallback = new LinkedHashMap<>();
            fallback.put("path", docsDir + "/kb-result.md");
            fallback.put("changeType", "MODIFIED");
            fallback.put("newContent", llmResponse);
            result.add(fallback);
        }
        return result;
    }

    private String buildTaskContext(Task task, List<TaskAgentResult> priorResults) {
        StringBuilder sb = new StringBuilder();
        sb.append("# Task: ").append(task.getTitle()).append("\n\n");
        if (task.getDescription() != null && !task.getDescription().isBlank()) {
            sb.append("## Beschreibung\n").append(task.getDescription()).append("\n\n");
        }

        for (TaskAgentResult r : priorResults) {
            if (r.getAgentRole() == AgentRole.AI_KNOWLEDGE_BASE) continue;
            sb.append("## ").append(r.getAgentRole().name()).append(" Ergebnis\n");
            if (r.getTextContent() != null) {
                sb.append(r.getTextContent()).append("\n\n");
            } else if (r.getMetadata() != null && r.getResultType() == AgentResultType.CODE_DIFF) {
                Map<String, Object> meta = agentResultService.parseMetadata(r);
                @SuppressWarnings("unchecked")
                List<Map<String, String>> files = (List<Map<String, String>>) meta.getOrDefault("files", List.of());
                if (!files.isEmpty()) {
                    sb.append("Geänderte Dateien:\n");
                    files.forEach(f -> sb.append("- ").append(f.get("path")).append("\n"));
                    sb.append("\n");
                }
            } else if (r.getMetadata() != null) {
                sb.append("(strukturierte Daten — Typ: ").append(r.getResultType()).append(")\n\n");
            }
        }

        if (task.getComments() != null && !task.getComments().isEmpty()) {
            sb.append("## Kommentare\n");
            task.getComments().forEach(c -> {
                if (c.getAuthorType() == CommentAuthorType.AGENT) {
                    String name = c.getAgent() != null ? c.getAgent().getName() : "Agent";
                    sb.append("**[Agent] ").append(name).append(":** ").append(c.getContent()).append("\n\n");
                } else {
                    sb.append("**[User]:** ").append(c.getContent()).append("\n\n");
                }
            });
        }
        return sb.toString();
    }
}
