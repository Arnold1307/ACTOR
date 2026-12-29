package com.actor.integration.mcp;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;

import static com.actor.integration.mcp.McpHttp.cap;
import static com.actor.integration.mcp.McpHttp.enc;

final class JiraMcpTools implements McpToolProvider {

    private static final String JSON = "application/json";
    /** Issue key (PROJ-123) or numeric issue id; anything else could alter the request path. */
    private static final Pattern ISSUE_KEY = Pattern.compile("[A-Za-z][A-Za-z0-9_]*-[0-9]+|[0-9]+");

    private final McpHttp http;

    JiraMcpTools(McpHttp http) {
        this.http = http;
    }

    @Override
    public List<McpToolDefinition> definitions(McpConnection connection) {
        return List.of(
                new McpToolDefinition("jira_search_issues", "Suche JIRA Issues via JQL",
                        """
                        {"type":"object","properties":{"jql":{"type":"string","description":"JQL-Abfrage z.B. project=PROJ AND status=Open"},"maxResults":{"type":"integer","default":10}},"required":["jql"]}"""),
                new McpToolDefinition("jira_get_issue", "Ruft ein JIRA Issue ab",
                        """
                        {"type":"object","properties":{"key":{"type":"string","description":"Issue-Key z.B. PROJ-123"}},"required":["key"]}"""),
                new McpToolDefinition("jira_create_issue", "Erstellt ein JIRA Issue",
                        """
                        {"type":"object","properties":{"project":{"type":"string"},"summary":{"type":"string"},"description":{"type":"string"},"type":{"type":"string","default":"Story"}},"required":["project","summary"]}"""),
                new McpToolDefinition("jira_add_comment", "Fügt einen Kommentar zu einem JIRA Issue hinzu",
                        """
                        {"type":"object","properties":{"key":{"type":"string"},"body":{"type":"string"}},"required":["key","body"]}""")
        );
    }

    @Override
    public String execute(String toolName, JSONObject input, String baseUrl, String token) throws IOException {
        if (McpHttp.isBlank(baseUrl)) return "Keine JIRA-URL konfiguriert.";
        String apiUrl = McpHttp.trimTrailingSlashes(baseUrl) + "/rest/api/3";
        // "email:token" means Atlassian Cloud basic auth, anything else is a bearer token
        String auth = token.contains(":")
                ? "Basic " + Base64.getEncoder().encodeToString(token.getBytes(StandardCharsets.UTF_8))
                : "Bearer " + token;

        return switch (toolName) {
            case "jira_search_issues" -> {
                String jql = input.optString("jql", "project is not EMPTY");
                int max = Math.min(input.optInt("maxResults", 10), 20);
                JSONObject json = new JSONObject(http.get(apiUrl + "/search?jql=" + enc(jql) + "&maxResults=" + max,
                        auth, JSON));
                JSONArray issues = json.optJSONArray("issues");
                if (issues == null || issues.isEmpty()) yield "Keine Issues gefunden für JQL: " + jql;
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < issues.length(); i++) {
                    JSONObject iss = issues.getJSONObject(i);
                    JSONObject fields = iss.optJSONObject("fields");
                    sb.append(iss.optString("key")).append(": ")
                      .append(fields != null ? fields.optString("summary") : "—").append("\n");
                }
                yield cap(sb.toString());
            }
            case "jira_get_issue" -> {
                String key = input.optString("key");
                if (!isIssueKey(key)) yield "Ungültiger Issue-Key: " + key;
                JSONObject json = new JSONObject(http.get(apiUrl + "/issue/" + key, auth, JSON));
                JSONObject fields = json.optJSONObject("fields");
                if (fields == null) yield "Issue nicht gefunden: " + key;
                StringBuilder sb = new StringBuilder();
                sb.append("Key: ").append(json.optString("key")).append("\n");
                sb.append("Summary: ").append(fields.optString("summary")).append("\n");
                if (!fields.isNull("status")) sb.append("Status: ").append(fields.getJSONObject("status").optString("name")).append("\n");
                if (!fields.isNull("assignee") && fields.get("assignee") instanceof JSONObject a)
                    sb.append("Assignee: ").append(a.optString("displayName")).append("\n");
                yield cap(sb.toString());
            }
            case "jira_create_issue" -> {
                JSONObject body = new JSONObject()
                        .put("fields", new JSONObject()
                                .put("project", new JSONObject().put("key", input.optString("project")))
                                .put("summary", input.optString("summary"))
                                .put("description", adfParagraph(input.optString("description", "")))
                                .put("issuetype", new JSONObject().put("name", input.optString("type", "Story"))));
                JSONObject json = new JSONObject(http.post(apiUrl + "/issue", auth, JSON, body.toString()));
                yield "Issue erstellt: " + json.optString("key") + " "
                        + apiUrl.replace("/rest/api/3", "") + "/browse/" + json.optString("key");
            }
            case "jira_add_comment" -> {
                String key = input.optString("key");
                if (!isIssueKey(key)) yield "Ungültiger Issue-Key: " + key;
                JSONObject body = new JSONObject().put("body", adfParagraph(input.optString("body")));
                http.post(apiUrl + "/issue/" + key + "/comment", auth, JSON, body.toString());
                yield "Kommentar hinzugefügt zu " + key;
            }
            default -> "Unbekanntes JIRA-Tool: " + toolName;
        };
    }

    private static boolean isIssueKey(String key) {
        return ISSUE_KEY.matcher(key).matches();
    }

    /** Atlassian Document Format with a single text paragraph. */
    private static JSONObject adfParagraph(String text) {
        return new JSONObject()
                .put("type", "doc").put("version", 1)
                .put("content", new JSONArray().put(new JSONObject()
                        .put("type", "paragraph")
                        .put("content", new JSONArray().put(new JSONObject()
                                .put("type", "text").put("text", text)))));
    }
}
