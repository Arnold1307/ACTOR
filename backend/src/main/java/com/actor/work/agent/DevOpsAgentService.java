package com.actor.work.agent;

import com.actor.integration.vcs.VcsClient;
import com.actor.integration.vcs.VcsClientFactory;
import com.actor.integration.vcs.VcsConnection;
import com.actor.integration.vcs.VcsConnectionRepository;
import com.actor.llm.LlmClient;
import com.actor.llm.PromptBuilder;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.work.task.CommentAuthorType;
import com.actor.work.task.Task;
import com.actor.work.task.TaskComment;
import com.actor.work.task.TaskCommentRepository;
import com.actor.work.task.TaskRepository;
import com.actor.identity.user.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class DevOpsAgentService {

    private static final Logger log = LoggerFactory.getLogger(DevOpsAgentService.class);

    private final TaskRepository taskRepository;
    private final TaskCommentRepository commentRepository;
    private final AgentRepository agentRepository;
    private final TaskAgentResultRepository agentResultRepository;
    private final TaskAgentResultService agentResultService;
    private final VcsConnectionRepository vcsConnectionRepository;
    private final VcsClientFactory vcsClientFactory;
    private final LlmClient llmClient;
    private final PromptBuilder promptBuilder;
    private final UserService userService;

    public DevOpsAgentService(TaskRepository taskRepository,
                               TaskCommentRepository commentRepository,
                               AgentRepository agentRepository,
                               TaskAgentResultRepository agentResultRepository,
                               TaskAgentResultService agentResultService,
                               VcsConnectionRepository vcsConnectionRepository,
                               VcsClientFactory vcsClientFactory,
                               LlmClient llmClient, PromptBuilder promptBuilder,
                               UserService userService) {
        this.taskRepository = taskRepository;
        this.commentRepository = commentRepository;
        this.agentRepository = agentRepository;
        this.agentResultRepository = agentResultRepository;
        this.agentResultService = agentResultService;
        this.vcsConnectionRepository = vcsConnectionRepository;
        this.vcsClientFactory = vcsClientFactory;
        this.llmClient = llmClient;
        this.promptBuilder = promptBuilder;
        this.userService = userService;
    }

    @Transactional
    public TaskAgentResultDto createPullRequest(UUID taskId, UUID userId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));

        Agent devopsAgent = agentRepository.findByRole(AgentRole.DEVOPS)
                .orElseThrow(() -> new ResourceNotFoundException("No DEVOPS agent configured"));

        // Require code to be pushed first
        TaskAgentResult coderResult = agentResultRepository.findByTaskIdAndAgentRole(taskId, AgentRole.CODER)
                .orElseThrow(() -> new IllegalStateException("Code muss zuerst gepusht werden."));
        Map<String, Object> coderMeta = agentResultService.parseMetadata(coderResult);
        if (!"PUSHED".equals(coderMeta.get("status"))) {
            throw new IllegalStateException("Code muss zuerst gepusht werden.");
        }

        String branchName = (String) coderMeta.get("branchName");
        String vcsConnectionId = (String) coderMeta.getOrDefault("vcsConnectionId", null);

        VcsConnection vcs = resolveVcs(task, vcsConnectionId);
        VcsClient client = vcsClientFactory.getClient(vcs);

        // Generate PR description via LLM
        String allResultsContext = buildAllResultsContext(taskId, task);
        String apiKey = userService.getLlmApiKey(userId);
        String model = (devopsAgent.getModel() != null && !devopsAgent.getModel().isBlank())
                ? devopsAgent.getModel() : userService.getLlmModel(userId);
        String prBody = llmClient.chat(apiKey, model, devopsAgent.getSystemPrompt(), allResultsContext);

        String prUrl = null;
        int prNumber = 0;
        String failure = null;
        try {
            prUrl = client.createPullRequest(vcs.getRepoUrl(), branchName,
                    "[ACTOR] " + task.getTitle(),
                    ChangeMessage.pullRequestBody(prBody, task, (String) coderMeta.get("model")),
                    vcs.getDefaultBranch() != null ? vcs.getDefaultBranch() : "main");
            prNumber = extractPrNumber(prUrl);
        } catch (Exception e) {
            log.warn("PR creation failed: {}", e.getMessage());
            failure = e.getMessage();
        }

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("prUrl", prUrl);
        metadata.put("prNumber", prNumber);
        metadata.put("branchName", branchName);
        metadata.put("vcsProvider", vcs.getProvider().name());
        metadata.put("prStatus", prUrl != null ? "OPEN" : "ERROR");
        metadata.put("pipelineStatus", null);
        metadata.put("pipelineUrl", null);
        metadata.put("mergedAt", null);
        metadata.put("lastCheckedAt", Instant.now().toString());

        TaskAgentResult result = agentResultService.upsertWithMetadata(
                taskId, AgentRole.DEVOPS, AgentResultType.PR_STATUS, metadata);

        // Audit comment
        String msg = prUrl != null ? "PR erstellt: " + prUrl : "PR-Erstellung fehlgeschlagen: " + failure;
        TaskComment comment = new TaskComment();
        comment.setTask(task);
        comment.setContent(msg);
        comment.setAuthorType(CommentAuthorType.AGENT);
        comment.setAgent(devopsAgent);
        commentRepository.save(comment);

        log.info("DevOps PR created for task {}: {}", taskId, prUrl);
        return agentResultService.toDto(result);
    }

    @Transactional(readOnly = true)
    public TaskAgentResultDto getPrStatus(UUID taskId) {
        return agentResultRepository.findByTaskIdAndAgentRole(taskId, AgentRole.DEVOPS)
                .map(agentResultService::toDto)
                .orElse(null);
    }

    private String buildAllResultsContext(UUID taskId, Task task) {
        StringBuilder sb = new StringBuilder();
        sb.append("# Task: ").append(task.getTitle()).append("\n\n");
        sb.append("## Beschreibung\n").append(task.getDescription()).append("\n\n");
        agentResultRepository.findAllByTaskId(taskId).forEach(r -> {
            if (r.getAgentRole() == AgentRole.DEVOPS) return;
            sb.append("## ").append(r.getAgentRole().name()).append("\n");
            if (r.getTextContent() != null) sb.append(r.getTextContent()).append("\n\n");
        });
        sb.append("\nErstelle eine professionelle PR-Beschreibung mit: Summary, Changes, Testing, Deployment Notes.");
        return sb.toString();
    }

    private VcsConnection resolveVcs(Task task, String vcsConnectionId) {
        if (vcsConnectionId != null) {
            try {
                return vcsConnectionRepository.findById(UUID.fromString(vcsConnectionId))
                        .orElseGet(() -> findFirstActive(task));
            } catch (IllegalArgumentException e) {
                return findFirstActive(task);
            }
        }
        return findFirstActive(task);
    }

    private VcsConnection findFirstActive(Task task) {
        UUID teamId = null;
        if (task.getSprint() != null) teamId = task.getSprint().getTeam().getId();
        else if (task.getBacklog() != null) teamId = task.getBacklog().getTeam().getId();
        if (teamId == null) throw new IllegalStateException("Task has no team");
        List<VcsConnection> conns = vcsConnectionRepository.findByTeamIdAndIsActiveTrue(teamId);
        if (conns.isEmpty()) throw new IllegalStateException("No active VCS connection");
        return conns.get(0);
    }

    private int extractPrNumber(String prUrl) {
        if (prUrl == null) return 0;
        String[] parts = prUrl.split("/");
        try { return Integer.parseInt(parts[parts.length - 1]); } catch (Exception e) { return 0; }
    }
}
