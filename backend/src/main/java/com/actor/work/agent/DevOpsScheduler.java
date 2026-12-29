package com.actor.work.agent;

import com.actor.integration.vcs.VcsClient;
import com.actor.integration.vcs.VcsClientFactory;
import com.actor.integration.vcs.VcsConnection;
import com.actor.integration.vcs.VcsConnectionRepository;
import com.actor.work.task.Task;
import com.actor.work.task.TaskColumn;
import com.actor.work.task.TaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class DevOpsScheduler {

    private static final Logger log = LoggerFactory.getLogger(DevOpsScheduler.class);

    private final TaskAgentResultRepository agentResultRepository;
    private final TaskAgentResultService agentResultService;
    private final TaskRepository taskRepository;
    private final VcsConnectionRepository vcsConnectionRepository;
    private final VcsClientFactory vcsClientFactory;
    private final AgentProactiveChatService proactiveChatService;

    public DevOpsScheduler(TaskAgentResultRepository agentResultRepository,
                            TaskAgentResultService agentResultService,
                            TaskRepository taskRepository,
                            VcsConnectionRepository vcsConnectionRepository,
                            VcsClientFactory vcsClientFactory,
                            AgentProactiveChatService proactiveChatService) {
        this.agentResultRepository = agentResultRepository;
        this.agentResultService = agentResultService;
        this.taskRepository = taskRepository;
        this.vcsConnectionRepository = vcsConnectionRepository;
        this.vcsClientFactory = vcsClientFactory;
        this.proactiveChatService = proactiveChatService;
    }

    @Scheduled(fixedDelay = 5 * 60 * 1000)
    @Transactional
    public void pollOpenPullRequests() {
        List<TaskAgentResult> prResults = agentResultRepository.findAllPrStatusResults();
        for (TaskAgentResult result : prResults) {
            Map<String, Object> meta = agentResultService.parseMetadata(result);
            String prStatus = (String) meta.getOrDefault("prStatus", "OPEN");
            // A merge can overtake its pipeline; the task may only finish once that is done.
            boolean awaitsPipeline = "MERGED".equals(prStatus) && isUnfinished(meta.get("pipelineStatus"));
            if (!"OPEN".equals(prStatus) && !awaitsPipeline) continue;

            try {
                pollSinglePr(result, meta);
            } catch (Exception e) {
                log.warn("Failed to poll PR for task {}: {}", result.getTask().getId(), e.getMessage());
            }
        }
    }

    private void pollSinglePr(TaskAgentResult result, Map<String, Object> meta) {
        String vcsProvider = (String) meta.get("vcsProvider");
        String branchName = (String) meta.get("branchName");
        Object prNumberObj = meta.get("prNumber");
        int prNumber = prNumberObj instanceof Number n ? n.intValue() : 0;

        if (prNumber == 0 || branchName == null) return;

        Task task = result.getTask();
        UUID teamId = resolveTeamId(task);
        if (teamId == null) return;

        List<VcsConnection> conns = vcsConnectionRepository.findByTeamIdAndIsActiveTrue(teamId);
        VcsConnection vcs = conns.stream()
                .filter(c -> c.getProvider().name().equals(vcsProvider))
                .findFirst()
                .orElse(conns.isEmpty() ? null : conns.get(0));
        if (vcs == null) return;

        VcsClient client = vcsClientFactory.getClient(vcs);
        VcsClient.PrInfo info;
        try {
            info = client.getPullRequestInfo(vcs.getRepoUrl(), prNumber);
        } catch (Exception e) {
            log.debug("PR info unavailable: {}", e.getMessage());
            return;
        }

        Map<String, Object> updatedMeta = new LinkedHashMap<>(meta);
        updatedMeta.put("prStatus", info.status());
        updatedMeta.put("pipelineStatus", info.pipelineStatus());
        updatedMeta.put("pipelineUrl", info.pipelineUrl());
        updatedMeta.put("mergedAt", info.mergedAt() != null ? info.mergedAt().toString() : null);
        updatedMeta.put("lastCheckedAt", Instant.now().toString());

        result.setMetadata(agentResultService.toJson(updatedMeta));
        result.setUpdatedAt(Instant.now());
        agentResultRepository.save(result);

        // Auto-FINISH when PR merged + pipeline ok
        if ("MERGED".equals(info.status())) {
            boolean pipelineOk = info.pipelineStatus() == null
                    || "SUCCESS".equals(info.pipelineStatus())
                    || "SKIPPED".equals(info.pipelineStatus());
            if (pipelineOk && task.getColumn() != TaskColumn.FINISH) {
                task.setColumn(TaskColumn.FINISH);
                taskRepository.save(task);
                log.info("Task {} auto-moved to FINISH after PR#{} merged", task.getId(), prNumber);
            }
        }

        // Notify assignee once per pipeline failure, not on every poll
        if ("FAILED".equals(info.pipelineStatus()) && !"FAILED".equals(meta.get("pipelineStatus"))) {
            String pipelineUrl = info.pipelineUrl() != null ? " " + info.pipelineUrl() : "";
            proactiveChatService.notify(task, AgentRole.DEVOPS,
                    "Pipeline für PR #" + prNumber + " ist fehlgeschlagen." + pipelineUrl);
        }
    }

    private static boolean isUnfinished(Object pipelineStatus) {
        return "RUNNING".equals(pipelineStatus) || "PENDING".equals(pipelineStatus);
    }

    private UUID resolveTeamId(Task task) {
        if (task.getSprint() != null) return task.getSprint().getTeam().getId();
        if (task.getBacklog() != null) return task.getBacklog().getTeam().getId();
        return null;
    }
}
