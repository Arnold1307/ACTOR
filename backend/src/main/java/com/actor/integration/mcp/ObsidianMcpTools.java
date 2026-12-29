package com.actor.integration.mcp;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.List;

import static com.actor.integration.mcp.McpHttp.cap;
import static com.actor.integration.mcp.McpHttp.enc;

final class ObsidianMcpTools implements McpToolProvider {

    private final McpHttp http;

    ObsidianMcpTools(McpHttp http) {
        this.http = http;
    }

    @Override
    public List<McpToolDefinition> definitions(McpConnection connection) {
        return List.of(
                new McpToolDefinition("obsidian_search_notes", "Suche in Obsidian-Notizen",
                        """
                        {"type":"object","properties":{"query":{"type":"string"}},"required":["query"]}"""),
                new McpToolDefinition("obsidian_get_note", "Liest Obsidian-Notiz",
                        """
                        {"type":"object","properties":{"path":{"type":"string","description":"Pfad zur Notiz z.B. Daily/2024-01-01.md"}},"required":["path"]}"""),
                new McpToolDefinition("obsidian_write_note", "Schreibt/Aktualisiert Obsidian-Notiz",
                        """
                        {"type":"object","properties":{"path":{"type":"string"},"content":{"type":"string"}},"required":["path","content"]}""")
        );
    }

    @Override
    public String execute(String toolName, JSONObject input, String serverUrl, String token) throws IOException {
        if (McpHttp.isBlank(serverUrl)) return "Keine Obsidian-Server-URL konfiguriert.";
        String base = McpHttp.trimTrailingSlashes(serverUrl);
        String auth = McpHttp.bearerOrNull(token);

        return switch (toolName) {
            case "obsidian_search_notes" -> {
                String query = input.optString("query");
                JSONArray results = new JSONArray(http.get(base + "/search/simple/?query=" + enc(query),
                        auth, "application/json"));
                if (results.isEmpty()) yield "Keine Notizen gefunden für: " + query;
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < Math.min(results.length(), 10); i++) {
                    sb.append("- ").append(results.getJSONObject(i).optString("path")).append("\n");
                }
                yield cap(sb.toString());
            }
            case "obsidian_get_note" ->
                    cap(http.get(base + "/vault/" + enc(input.optString("path")), auth, "text/plain"));
            case "obsidian_write_note" -> {
                String path = input.optString("path");
                http.put(base + "/vault/" + enc(path), auth, "text/markdown", input.optString("content"));
                yield "Notiz gespeichert: " + path;
            }
            default -> "Unbekanntes Obsidian-Tool: " + toolName;
        };
    }
}
