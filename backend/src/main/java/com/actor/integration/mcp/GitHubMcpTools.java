package com.actor.integration.mcp;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static com.actor.integration.mcp.McpHttp.cap;
import static com.actor.integration.mcp.McpHttp.enc;

final class GitHubMcpTools implements McpToolProvider {

    private static final String DEFAULT_API_BASE = "https://api.github.com";
    private static final String ACCEPT = "application/vnd.github+json";

    private final McpHttp http;
    private final String apiBase;

    GitHubMcpTools(McpHttp http) {
        this(http, DEFAULT_API_BASE);
    }

    /** Package-private for tests that point the provider at a local server. */
    GitHubMcpTools(McpHttp http, String apiBase) {
        this.http = http;
        this.apiBase = apiBase;
    }

    @Override
    public List<McpToolDefinition> definitions(McpConnection connection) {
        return List.of(
                new McpToolDefinition("github_search_code", "Suche Code im GitHub-Repository",
                        """
                        {"type":"object","properties":{"query":{"type":"string","description":"Suchbegriff"},"extension":{"type":"string","description":"Dateiendung-Filter z.B. java"}},"required":["query"]}"""),
                new McpToolDefinition("github_list_pull_requests", "Listet Pull Requests auf",
                        """
                        {"type":"object","properties":{"state":{"type":"string","enum":["open","closed","all"],"description":"Status-Filter"}}}"""),
                new McpToolDefinition("github_get_file", "Liest Dateiinhalt aus dem Repository",
                        """
                        {"type":"object","properties":{"path":{"type":"string","description":"Dateipfad im Repository"},"ref":{"type":"string","description":"Branch oder Commit"}},"required":["path"]}"""),
                new McpToolDefinition("github_create_issue", "Erstellt ein GitHub Issue",
                        """
                        {"type":"object","properties":{"title":{"type":"string"},"body":{"type":"string"}},"required":["title"]}""")
        );
    }

    @Override
    public String execute(String toolName, JSONObject input, String repoUrl, String token) throws IOException {
        String ownerRepo = extractOwnerRepo(repoUrl);
        String auth = "Bearer " + token;

        return switch (toolName) {
            case "github_search_code" -> {
                String query = input.optString("query") + (ownerRepo != null ? " repo:" + ownerRepo : "");
                String res = http.get(apiBase + "/search/code?q=" + enc(query) + "&per_page=5", auth, ACCEPT);
                JSONArray items = new JSONObject(res).optJSONArray("items");
                if (items == null || items.isEmpty()) yield "Kein Code gefunden für: " + query;
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < Math.min(items.length(), 5); i++) {
                    JSONObject item = items.getJSONObject(i);
                    sb.append("- ").append(item.optString("path")).append(" in ")
                      .append(item.optJSONObject("repository") != null
                              ? item.getJSONObject("repository").optString("full_name") : "?").append("\n");
                }
                yield cap(sb.toString());
            }
            case "github_list_pull_requests" -> {
                if (ownerRepo == null) yield "Kein Repository konfiguriert.";
                String state = input.optString("state", "open");
                String res = http.get(apiBase + "/repos/" + ownerRepo + "/pulls?state=" + enc(state) + "&per_page=10",
                        auth, ACCEPT);
                JSONArray prs = new JSONArray(res);
                if (prs.isEmpty()) yield "Keine Pull Requests gefunden.";
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < prs.length(); i++) {
                    JSONObject pr = prs.getJSONObject(i);
                    sb.append("#").append(pr.optInt("number")).append(": ")
                      .append(pr.optString("title")).append(" [").append(pr.optString("state")).append("]\n");
                }
                yield cap(sb.toString());
            }
            case "github_get_file" -> {
                if (ownerRepo == null) yield "Kein Repository konfiguriert.";
                String path = input.optString("path");
                String ref = input.optString("ref", "");
                String url = apiBase + "/repos/" + ownerRepo + "/contents/" + enc(path)
                        + (ref.isBlank() ? "" : "?ref=" + enc(ref));
                String encoded = new JSONObject(http.get(url, auth, ACCEPT)).optString("content", "");
                if (encoded.isBlank()) yield "Datei leer oder nicht gefunden.";
                yield cap(new String(Base64.getMimeDecoder().decode(encoded), StandardCharsets.UTF_8));
            }
            case "github_create_issue" -> {
                if (ownerRepo == null) yield "Kein Repository konfiguriert.";
                JSONObject body = new JSONObject()
                        .put("title", input.optString("title"))
                        .put("body", input.optString("body", ""));
                JSONObject json = new JSONObject(http.post(apiBase + "/repos/" + ownerRepo + "/issues",
                        auth, ACCEPT, body.toString()));
                yield "Issue erstellt: #" + json.optInt("number") + " " + json.optString("html_url");
            }
            default -> "Unbekanntes GitHub-Tool: " + toolName;
        };
    }

    static String extractOwnerRepo(String repoUrl) {
        if (repoUrl == null || repoUrl.isBlank()) return null;
        String cleaned = repoUrl.replaceAll("\\.git$", "").replaceAll("/+$", "");
        // https://github.com/owner/repo
        String[] parts = cleaned.split("/");
        if (parts.length >= 2) return parts[parts.length - 2] + "/" + parts[parts.length - 1];
        return null;
    }
}
