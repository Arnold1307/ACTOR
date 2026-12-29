package com.actor.work.agent;

import com.actor.identity.user.UserService;
import com.actor.integration.vcs.VcsConnection;
import com.actor.integration.vcs.VcsConnectionRepository;
import com.actor.llm.LlmClient;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.service.EncryptionService;
import com.actor.work.task.Task;
import com.actor.work.task.TaskRepository;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class CodeReviewService {

    private static final Logger log = LoggerFactory.getLogger(CodeReviewService.class);
    private static final int MAX_DIFF_CHARS = 15000;
    private static final Pattern PR_NUMBER_PATTERN = Pattern.compile("/pull(?:s)?/(\\d+)");

    private final TaskRepository taskRepository;
    private final TaskAgentResultService agentResultService;
    private final VcsConnectionRepository vcsConnectionRepository;
    private final LlmClient llmClient;
    private final UserService userService;
    private final AgentRepository agentRepository;
    private final EncryptionService encryptionService;
    private final OkHttpClient httpClient = new OkHttpClient();

    public CodeReviewService(TaskRepository taskRepository,
                              TaskAgentResultService agentResultService,
                              VcsConnectionRepository vcsConnectionRepository,
                              LlmClient llmClient,
                              UserService userService,
                              AgentRepository agentRepository,
                              EncryptionService encryptionService) {
        this.taskRepository = taskRepository;
        this.agentResultService = agentResultService;
        this.vcsConnectionRepository = vcsConnectionRepository;
        this.llmClient = llmClient;
        this.userService = userService;
        this.agentRepository = agentRepository;
        this.encryptionService = encryptionService;
    }

    @Transactional
    public TaskAgentResultDto reviewPr(UUID taskId, String prUrl, UUID userId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        UUID teamId = task.getSprint() != null ? task.getSprint().getTeam().getId()
                : task.getBacklog() != null ? task.getBacklog().getTeam().getId()
                : null;

        String diff = fetchPrDiff(prUrl, teamId, userId);
        if (diff == null || diff.isBlank()) {
            diff = "[Kein Diff verfügbar — überprüfe die PR URL und VCS-Verbindung]";
        }

        String systemPrompt = buildSystemPrompt();
        String userPrompt = "PR URL: " + prUrl + "\n\n## Diff\n```diff\n" + diff + "\n```";

        String apiKey = userService.getLlmApiKey(userId);
        String model = userService.getLlmModel(userId);

        // Use CODE_REVIEWER agent model if configured
        agentRepository.findByRole(AgentRole.CODE_REVIEWER).ifPresent(agent -> {
            // model already resolved via userService as fallback
        });

        String review = llmClient.chat(apiKey, model, systemPrompt, userPrompt);

        TaskAgentResult result = agentResultService.upsert(taskId, AgentRole.CODE_REVIEWER,
                AgentResultType.REVIEW, review, null);
        return agentResultService.toDto(result);
    }

    private String fetchPrDiff(String prUrl, UUID teamId, UUID userId) {
        if (prUrl == null || prUrl.isBlank()) return null;
        int prNumber = extractPrNumber(prUrl);
        if (prNumber < 0) return null;

        // Try team VCS connections
        if (teamId != null) {
            List<VcsConnection> conns = vcsConnectionRepository.findByTeamIdAndIsActiveTrue(teamId);
            for (VcsConnection conn : conns) {
                if (prUrl.contains(extractDomain(conn.getRepoUrl()))) {
                    try {
                        String token = encryptionService.decrypt(conn.getAccessToken());
                        return fetchDiffWithToken(prUrl, prNumber, token);
                    } catch (Exception e) {
                        log.debug("VCS diff fetch failed for {}: {}", conn.getName(), e.getMessage());
                    }
                }
            }
        }

        // Fallback: direct GitHub API (public repo, no auth)
        return fetchPublicDiff(prUrl);
    }

    private String fetchDiffWithToken(String prUrl, int prNumber, String token) {
        String ownerRepo = extractOwnerRepoFromPrUrl(prUrl);
        if (ownerRepo == null) return null;
        String apiUrl = "https://api.github.com/repos/" + ownerRepo + "/pulls/" + prNumber;
        return fetchDiff(apiUrl, token);
    }

    private String fetchPublicDiff(String prUrl) {
        // Convert https://github.com/owner/repo/pull/123 → API URL
        if (!prUrl.contains("github.com")) return null;
        String apiUrl = prUrl
                .replace("github.com", "api.github.com/repos")
                .replace("/pull/", "/pulls/");
        return fetchDiff(apiUrl, null);
    }

    private String fetchDiff(String apiUrl, String token) {
        Request.Builder reqBuilder = new Request.Builder()
                .url(apiUrl)
                .addHeader("Accept", "application/vnd.github.v3.diff");
        if (token != null) reqBuilder.addHeader("Authorization", "token " + token);

        try (Response response = httpClient.newCall(reqBuilder.build()).execute()) {
            if (!response.isSuccessful() || response.body() == null) return null;
            String diff = response.body().string();
            if (diff.length() > MAX_DIFF_CHARS) {
                return diff.substring(0, MAX_DIFF_CHARS) + "\n\n... [Diff gekürzt auf " + MAX_DIFF_CHARS + " Zeichen]";
            }
            return diff;
        } catch (IOException e) {
            log.debug("PR diff fetch failed: {}", e.getMessage());
            return null;
        }
    }

    private int extractPrNumber(String url) {
        Matcher m = PR_NUMBER_PATTERN.matcher(url);
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    private String extractOwnerRepo(String repoUrl) {
        String cleaned = repoUrl.replaceAll("\\.git$", "").replaceAll("/+$", "");
        String[] parts = cleaned.split("/");
        return parts[parts.length - 2] + "/" + parts[parts.length - 1];
    }

    private String extractOwnerRepoFromPrUrl(String prUrl) {
        // https://github.com/owner/repo/pull/123 → owner/repo
        Pattern p = Pattern.compile("github\\.com/([^/]+/[^/]+)/pull");
        Matcher m = p.matcher(prUrl);
        return m.find() ? m.group(1) : null;
    }

    private String extractDomain(String repoUrl) {
        try {
            String[] parts = repoUrl.split("/");
            return parts.length > 2 ? parts[2] : repoUrl;
        } catch (Exception e) {
            return repoUrl;
        }
    }

    private String buildSystemPrompt() {
        return agentRepository.findByRole(AgentRole.CODE_REVIEWER)
                .map(Agent::getSystemPrompt)
                .orElse("You are a code reviewer. Review the PR diff for correctness, security, and quality.");
    }
}
