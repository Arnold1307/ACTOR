package com.actor.work.backlog;

import com.actor.integration.mcp.McpConnection;
import com.actor.integration.mcp.McpConnectionRepository;
import com.actor.integration.mcp.McpProvider;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.exception.UnauthorizedException;
import com.actor.shared.service.EncryptionService;
import com.actor.work.task.Task;
import com.actor.work.task.TaskColumn;
import com.actor.work.task.TaskPriority;
import com.actor.work.task.TaskRepository;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class JiraImportService {

    private static final Logger log = LoggerFactory.getLogger(JiraImportService.class);
    private static final int DEFAULT_MAX = 50;

    private final McpConnectionRepository mcpConnectionRepository;
    private final BacklogRepository backlogRepository;
    private final TaskRepository taskRepository;
    private final EncryptionService encryptionService;
    private final OkHttpClient httpClient = new OkHttpClient.Builder()
            .readTimeout(30, TimeUnit.SECONDS)
            .build();

    public JiraImportService(McpConnectionRepository mcpConnectionRepository,
                              BacklogRepository backlogRepository,
                              TaskRepository taskRepository,
                              EncryptionService encryptionService) {
        this.mcpConnectionRepository = mcpConnectionRepository;
        this.backlogRepository = backlogRepository;
        this.taskRepository = taskRepository;
        this.encryptionService = encryptionService;
    }

    @Transactional
    public JiraImportResult importIssues(UUID teamId, JiraImportRequest req) {
        McpConnection conn = mcpConnectionRepository.findById(req.connectionId())
                .orElseThrow(() -> new ResourceNotFoundException("MCP connection not found"));
        if (!conn.getTeam().getId().equals(teamId)) {
            throw new UnauthorizedException("Connection does not belong to this team");
        }
        if (conn.getProvider() != McpProvider.JIRA) {
            throw new IllegalArgumentException("Connection is not a JIRA connection");
        }

        Backlog backlog = backlogRepository.findByTeamId(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Backlog not found"));

        String token = encryptionService.decrypt(conn.getPersonalToken());
        String authHeader = token.contains(":")
                ? "Basic " + Base64.getEncoder().encodeToString(token.getBytes(StandardCharsets.UTF_8))
                : "Bearer " + token;

        String baseUrl = conn.getServerUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("JIRA server URL not configured");
        }
        if (baseUrl.endsWith("/")) baseUrl = baseUrl.substring(0, baseUrl.length() - 1);

        int limit = req.maxResults() != null ? Math.min(req.maxResults(), 100) : DEFAULT_MAX;
        String jql = req.jql() != null && !req.jql().isBlank() ? req.jql() : "ORDER BY created DESC";

        String url = baseUrl + "/rest/api/2/search?jql=" + URLEncoder.encode(jql, StandardCharsets.UTF_8)
                + "&maxResults=" + limit + "&fields=summary,description,priority,issuetype,status";

        Request httpReq = new Request.Builder()
                .url(url)
                .addHeader("Authorization", authHeader)
                .addHeader("Accept", "application/json")
                .build();

        JSONArray issues;
        try (Response response = httpClient.newCall(httpReq).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                log.error("JIRA search failed: {} {}", response.code(), url);
                throw new RuntimeException("JIRA API error: " + response.code());
            }
            JSONObject json = new JSONObject(response.body().string());
            issues = json.optJSONArray("issues");
            if (issues == null) issues = new JSONArray();
        } catch (IOException e) {
            throw new RuntimeException("JIRA connection failed: " + e.getMessage(), e);
        }

        List<String> importedKeys = new ArrayList<>();
        int skipped = 0;

        for (int i = 0; i < issues.length(); i++) {
            JSONObject issue = issues.getJSONObject(i);
            String key = issue.optString("key", "");
            JSONObject fields = issue.optJSONObject("fields");
            if (fields == null) { skipped++; continue; }

            String summary = fields.optString("summary", "").trim();
            if (summary.isBlank()) { skipped++; continue; }

            String description = extractDescription(fields);
            TaskPriority priority = mapPriority(fields);

            Task task = new Task();
            task.setTitle(summary.length() > 255 ? summary.substring(0, 252) + "..." : summary);
            task.setDescription((key.isBlank() ? "" : "[" + key + "] ") + description);
            task.setPriority(priority);
            task.setColumn(TaskColumn.REQUIREMENT_ENGINEER);
            task.setBacklog(backlog);
            taskRepository.save(task);
            importedKeys.add(key);
        }

        return new JiraImportResult(importedKeys.size(), skipped, importedKeys);
    }

    private String extractDescription(JSONObject fields) {
        Object descObj = fields.opt("description");
        if (descObj == null || descObj == JSONObject.NULL) return "";
        if (descObj instanceof String s) return s.trim();
        // Atlassian Document Format (ADF)
        if (descObj instanceof JSONObject adf) {
            return extractAdfText(adf).trim();
        }
        return descObj.toString().trim();
    }

    private String extractAdfText(JSONObject node) {
        StringBuilder sb = new StringBuilder();
        String type = node.optString("type");
        if ("text".equals(type)) {
            sb.append(node.optString("text", ""));
        }
        JSONArray content = node.optJSONArray("content");
        if (content != null) {
            for (int i = 0; i < content.length(); i++) {
                sb.append(extractAdfText(content.getJSONObject(i)));
            }
            if ("paragraph".equals(type) || "heading".equals(type)) sb.append("\n");
        }
        return sb.toString();
    }

    private TaskPriority mapPriority(JSONObject fields) {
        JSONObject priorityObj = fields.optJSONObject("priority");
        if (priorityObj == null) return TaskPriority.MEDIUM;
        String name = priorityObj.optString("name", "").toLowerCase();
        return switch (name) {
            case "highest", "blocker", "critical" -> TaskPriority.CRITICAL;
            case "high" -> TaskPriority.HIGH;
            case "low", "lowest", "trivial" -> TaskPriority.LOW;
            default -> TaskPriority.MEDIUM;
        };
    }
}
