package com.actor.work.agent;

import com.actor.integration.vcs.FileContent;
import com.actor.integration.vcs.PushBranch;
import com.actor.integration.vcs.VcsClient;
import com.actor.integration.vcs.VcsClientFactory;
import com.actor.integration.vcs.VcsConnection;
import com.actor.integration.vcs.VcsConnectionRepository;
import com.actor.integration.vcs.VcsProvider;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.work.task.Task;
import com.actor.work.task.TaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PushCodeService {

    private static final Logger log = LoggerFactory.getLogger(PushCodeService.class);

    private final TaskRepository taskRepository;
    private final TaskAgentResultRepository resultRepository;
    private final TaskAgentResultService resultService;
    private final VcsConnectionRepository vcsConnectionRepository;
    private final VcsClientFactory vcsClientFactory;

    public PushCodeService(TaskRepository taskRepository,
                            TaskAgentResultRepository resultRepository,
                            TaskAgentResultService resultService,
                            VcsConnectionRepository vcsConnectionRepository,
                            VcsClientFactory vcsClientFactory) {
        this.taskRepository = taskRepository;
        this.resultRepository = resultRepository;
        this.resultService = resultService;
        this.vcsConnectionRepository = vcsConnectionRepository;
        this.vcsClientFactory = vcsClientFactory;
    }

    @Transactional
    public PushCodeResultDto pushCode(UUID taskId, PushCodeRequest request, UUID userId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));

        TaskAgentResult coderResult = resultRepository.findByTaskIdAndAgentRole(taskId, AgentRole.CODER)
                .orElseThrow(() -> new IllegalStateException("Kein Code generiert. Bitte zuerst den Coder Agent ausführen."));

        if (coderResult.getResultType() != AgentResultType.CODE_DIFF) {
            throw new IllegalStateException("Ergebnis ist kein Code-Diff");
        }

        Map<String, Object> meta = resultService.parseMetadata(coderResult);

        String vcsConnectionId = (String) meta.get("vcsConnectionId");
        VcsConnection vcs = vcsConnectionId != null
                ? vcsConnectionRepository.findById(UUID.fromString(vcsConnectionId))
                        .orElseGet(() -> findFirstActiveVcs(task, userId))
                : findFirstActiveVcs(task, userId);

        VcsClient client = vcsClientFactory.getClient(vcs);
        String requestedBranch = request.branchName() != null && !request.branchName().isBlank()
                ? request.branchName()
                : "actor/task-" + taskId.toString().substring(0, 8);
        String branchName = PushBranch.require(requestedBranch, client, vcs);

        @SuppressWarnings("unchecked")
        List<Map<String, String>> fileEntries = (List<Map<String, String>>) meta.getOrDefault("files", List.of());
        List<FileContent> files = fileEntries.stream()
                .map(f -> new FileContent(f.get("path"), f.get("content")))
                .toList();

        try {
            client.createBranch(vcs.getRepoUrl(), branchName, vcs.getDefaultBranch());
        } catch (Exception e) {
            log.warn("Branch may already exist ({}): {}", branchName, e.getMessage());
        }

        if (!files.isEmpty()) {
            client.pushFiles(vcs.getRepoUrl(), branchName, files,
                    ChangeMessage.commit("feat", task, (String) meta.get("model")));
        }

        String branchUrl = buildBranchUrl(vcs.getProvider(), vcs.getRepoUrl(), branchName);

        Map<String, Object> updatedMeta = new LinkedHashMap<>(meta);
        updatedMeta.put("status", "PUSHED");
        updatedMeta.put("branchName", branchName);
        updatedMeta.put("branchUrl", branchUrl);
        updatedMeta.put("pushedAt", Instant.now().toString());
        updatedMeta.put("vcsProvider", vcs.getProvider().name());

        coderResult.setMetadata(resultService.toJson(updatedMeta));
        coderResult.setUpdatedAt(Instant.now());
        TaskAgentResult saved = resultRepository.save(coderResult);

        log.info("Code pushed to branch {} for task {}", branchName, taskId);
        return new PushCodeResultDto(branchName, branchUrl, vcs.getProvider().name(),
                resultService.toDto(saved));
    }

    @Transactional
    public TaskAgentResultDto pushDocs(UUID taskId, PushDocsRequest request, UUID userId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));

        TaskAgentResult kbResult = resultRepository.findByTaskIdAndAgentRole(taskId, AgentRole.AI_KNOWLEDGE_BASE)
                .orElseThrow(() -> new IllegalStateException("Keine Dokumentänderungen vorhanden. Bitte zuerst den KB Agent ausführen."));

        Map<String, Object> meta = resultService.parseMetadata(kbResult);

        VcsConnection vcs = findFirstActiveVcs(task, userId);
        VcsClient client = vcsClientFactory.getClient(vcs);
        String branchName = PushBranch.require(determineBranch(request, meta, taskId), client, vcs);

        try {
            client.createBranch(vcs.getRepoUrl(), branchName, vcs.getDefaultBranch());
        } catch (Exception e) {
            log.warn("Branch may already exist ({}): {}", branchName, e.getMessage());
        }

        @SuppressWarnings("unchecked")
        List<Map<String, String>> docFiles = (List<Map<String, String>>) meta.getOrDefault("docFiles", List.of());
        List<FileContent> files = docFiles.stream()
                .filter(f -> !"DELETED".equals(f.get("changeType")))
                .map(f -> new FileContent(f.get("path"), f.get("newContent")))
                .toList();

        if (!files.isEmpty()) {
            client.pushFiles(vcs.getRepoUrl(), branchName, files,
                    ChangeMessage.commit("docs", task, (String) meta.get("model")));
        }

        Map<String, Object> updatedMeta = new LinkedHashMap<>(meta);
        updatedMeta.put("status", "PUSHED");
        updatedMeta.put("pushedAt", Instant.now().toString());
        updatedMeta.put("coderBranchName", branchName);
        updatedMeta.put("branchUrl", buildBranchUrl(vcs.getProvider(), vcs.getRepoUrl(), branchName));

        kbResult.setMetadata(resultService.toJson(updatedMeta));
        kbResult.setUpdatedAt(Instant.now());
        TaskAgentResult saved = resultRepository.save(kbResult);

        log.info("Docs pushed to branch {} for task {}", branchName, taskId);
        return resultService.toDto(saved);
    }

    private String determineBranch(PushDocsRequest request, Map<String, Object> meta, UUID taskId) {
        if (request != null && request.branchName() != null && !request.branchName().isBlank()) {
            return request.branchName();
        }
        String coderBranch = (String) meta.get("coderBranchName");
        if (coderBranch != null && !coderBranch.isBlank()) return coderBranch;
        return "actor/docs-" + taskId.toString().substring(0, 8);
    }

    private VcsConnection findFirstActiveVcs(Task task, UUID userId) {
        UUID teamId = null;
        if (task.getSprint() != null) teamId = task.getSprint().getTeam().getId();
        else if (task.getBacklog() != null) teamId = task.getBacklog().getTeam().getId();
        if (teamId == null) throw new IllegalStateException("Task has no team");

        List<VcsConnection> conns = vcsConnectionRepository.findByTeamIdAndUserIdAndIsActiveTrue(teamId, userId);
        if (conns.isEmpty()) throw new IllegalStateException(
                "Keine VCS-Verbindung konfiguriert. Bitte zuerst unter Einstellungen eine Verbindung einrichten.");
        return conns.get(0);
    }

    static String buildBranchUrl(VcsProvider provider, String repoUrl, String branch) {
        String base = repoUrl.replaceAll("/+$", "");
        return switch (provider) {
            case GITHUB    -> base + "/tree/" + branch;
            case GITLAB    -> base + "/-/tree/" + branch;
            case BITBUCKET -> base + "/src/" + branch;
        };
    }
}
