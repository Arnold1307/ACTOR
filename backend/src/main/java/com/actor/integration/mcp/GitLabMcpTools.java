package com.actor.integration.mcp;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.List;

import static com.actor.integration.mcp.McpHttp.cap;
import static com.actor.integration.mcp.McpHttp.enc;

final class GitLabMcpTools implements McpToolProvider {

    private static final String DEFAULT_API_BASE = "https://gitlab.com/api/v4";
    private static final String TOKEN_HEADER = "PRIVATE-TOKEN";

    private final McpHttp http;
    private final String apiBase;

    GitLabMcpTools(McpHttp http) {
        this(http, DEFAULT_API_BASE);
    }

    /** Package-private for tests that point the provider at a local server. */
    GitLabMcpTools(McpHttp http, String apiBase) {
        this.http = http;
        this.apiBase = apiBase;
    }

    @Override
    public List<McpToolDefinition> definitions(McpConnection connection) {
        return List.of(
                new McpToolDefinition("gitlab_search_code", "Suche Code im GitLab-Projekt",
                        """
                        {"type":"object","properties":{"query":{"type":"string","description":"Suchbegriff"}},"required":["query"]}"""),
                new McpToolDefinition("gitlab_list_merge_requests", "Listet Merge Requests auf",
                        """
                        {"type":"object","properties":{"state":{"type":"string","enum":["opened","closed","merged","all"]}}}"""),
                new McpToolDefinition("gitlab_get_file", "Liest Dateiinhalt aus dem GitLab-Projekt",
                        """
                        {"type":"object","properties":{"path":{"type":"string"},"ref":{"type":"string"}},"required":["path"]}"""),
                new McpToolDefinition("gitlab_create_issue", "Erstellt ein GitLab Issue",
                        """
                        {"type":"object","properties":{"title":{"type":"string"},"description":{"type":"string"}},"required":["title"]}""")
        );
    }

    @Override
    public String execute(String toolName, JSONObject input, String repoUrl, String token) throws IOException {
        String project = apiBase + "/projects/" + extractProjectId(repoUrl);

        return switch (toolName) {
            case "gitlab_search_code" -> {
                String query = input.optString("query");
                String res = http.get(project + "/search?scope=blobs&search=" + enc(query) + "&per_page=5",
                        null, null, TOKEN_HEADER, token);
                JSONArray items = new JSONArray(res);
                if (items.isEmpty()) yield "Kein Code gefunden für: " + query;
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < Math.min(items.length(), 5); i++) {
                    sb.append("- ").append(items.getJSONObject(i).optString("path")).append("\n");
                }
                yield cap(sb.toString());
            }
            case "gitlab_list_merge_requests" -> {
                String state = input.optString("state", "opened");
                String res = http.get(project + "/merge_requests?state=" + enc(state) + "&per_page=10",
                        null, null, TOKEN_HEADER, token);
                JSONArray mrs = new JSONArray(res);
                if (mrs.isEmpty()) yield "Keine Merge Requests gefunden.";
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < mrs.length(); i++) {
                    JSONObject mr = mrs.getJSONObject(i);
                    sb.append("!").append(mr.optInt("iid")).append(": ")
                      .append(mr.optString("title")).append(" [").append(mr.optString("state")).append("]\n");
                }
                yield cap(sb.toString());
            }
            case "gitlab_get_file" -> {
                String path = enc(input.optString("path"));
                String ref = input.optString("ref", "main");
                yield cap(http.get(project + "/repository/files/" + path + "/raw?ref=" + enc(ref),
                        null, null, TOKEN_HEADER, token));
            }
            case "gitlab_create_issue" -> {
                JSONObject body = new JSONObject()
                        .put("title", input.optString("title"))
                        .put("description", input.optString("description", ""));
                JSONObject json = new JSONObject(http.post(project + "/issues",
                        null, "application/json", body.toString(), TOKEN_HEADER, token));
                yield "Issue erstellt: #" + json.optInt("iid") + " " + json.optString("web_url");
            }
            default -> "Unbekanntes GitLab-Tool: " + toolName;
        };
    }

    static String extractProjectId(String repoUrl) {
        if (repoUrl == null || repoUrl.isBlank()) return "0";
        String cleaned = repoUrl.replaceAll("\\.git$", "").replaceAll("/+$", "");
        if (cleaned.contains("//")) {
            String path = cleaned.substring(cleaned.indexOf("//") + 2);
            if (path.contains("/")) path = path.substring(path.indexOf("/") + 1);
            return enc(path);
        }
        return cleaned;
    }
}
