package com.actor.integration.mcp;

import org.json.JSONObject;
import org.json.JSONArray;

import java.io.IOException;
import java.util.List;

import static com.actor.integration.mcp.McpHttp.cap;
import static com.actor.integration.mcp.McpHttp.enc;

/** Project knowledge, documentation and commit-exact code-wiki references from company-brain. */
final class CompanyBrainMcpTools implements McpToolProvider {

    private static final String JSON = "application/json";

    private final McpHttp http;

    CompanyBrainMcpTools(McpHttp http) {
        this.http = http;
    }

    @Override
    public List<McpToolDefinition> definitions(McpConnection connection) {
        return List.of(
                new McpToolDefinition("brain_search",
                        "Durchsucht Fachdoku, Code-Wiki und Projektwissen in company-brain",
                        """
                        {"type":"object","properties":{"query":{"type":"string","description":"Suchbegriff"}},"required":["query"]}"""),
                new McpToolDefinition("brain_resolve_wiki_ref",
                        "Löst eine commit-genaue Code-Wiki-Referenz auf, z. B. gruppe/projekt/wiki/architektur.md#abschnitt@sha",
                        """
                        {"type":"object","properties":{"ref":{"type":"string","description":"Wiki-Referenz [projekt/]wiki/<seite>.md[#anker][@sha]"},"project":{"type":"string","description":"Optionaler Projektpfad, falls die Referenz keinen enthält"}},"required":["ref"]}"""),
                new McpToolDefinition("brain_read_document",
                        "Liest ein Dokument einer Wissensquelle aus company-brain",
                        """
                        {"type":"object","properties":{"source":{"type":"integer","description":"ID der Wissensquelle"},"path":{"type":"string","description":"Pfad des Dokuments, z. B. docs/architektur.md"},"ref":{"type":"string","description":"Optionaler Branch oder Commit"}},"required":["source","path"]}"""),
                new McpToolDefinition("brain_list_projects",
                        "Listet die in company-brain lesbaren Projekte mit Go-live-Stand auf",
                        """
                        {"type":"object","properties":{},"required":[]}"""),
                new McpToolDefinition("brain_context_for_files",
                        "Sucht vor einer Änderung lesbare Fachdoku und Code-Wiki zu bis zu zehn Dateien",
                        """
                        {"type":"object","properties":{"paths":{"type":"array","minItems":1,"maxItems":10,"items":{"type":"string"},"description":"Repo-relative Dateipfade"}},"required":["paths"]}""")
        );
    }

    @Override
    public String execute(String toolName, JSONObject input, String serverUrl, String token) throws IOException {
        if (McpHttp.isBlank(serverUrl)) return "Keine company-brain URL konfiguriert.";
        String baseUrl = McpHttp.trimTrailingSlashes(serverUrl);
        String auth = McpHttp.bearerOrNull(token);

        return switch (toolName) {
            case "brain_search" ->
                    cap(http.get(baseUrl + "/api/search?q=" + enc(input.optString("query", "")), auth, JSON));
            case "brain_resolve_wiki_ref" -> {
                String project = input.optString("project", "");
                String url = baseUrl + "/api/ref?ref=" + enc(input.optString("ref", ""))
                        + (project.isBlank() ? "" : "&project=" + enc(project));
                yield cap(http.get(url, auth, JSON));
            }
            case "brain_read_document" -> {
                String source = input.opt("source") == null ? "" : String.valueOf(input.opt("source"));
                String ref = input.optString("ref", "");
                String url = baseUrl + "/api/documents?source=" + enc(source)
                        + "&path=" + enc(input.optString("path", ""))
                        + (ref.isBlank() ? "" : "&ref=" + enc(ref));
                yield cap(http.get(url, auth, JSON));
            }
            case "brain_list_projects" -> cap(http.get(baseUrl + "/api/projects", auth, JSON));
            case "brain_context_for_files" -> contextForFiles(baseUrl, auth, input);
            default -> "Unbekanntes company-brain-Tool: " + toolName;
        };
    }

    private String contextForFiles(String baseUrl, String auth, JSONObject input) throws IOException {
        JSONArray paths = input.optJSONArray("paths");
        if (paths == null || paths.isEmpty() || paths.length() > 10) {
            return "Ein bis zehn Dateipfade sind erforderlich.";
        }
        for (Object path : paths) {
            if (!(path instanceof String value) || value.isBlank()) return "Ungültiger Dateipfad.";
        }
        JSONObject request = new JSONObject().put("jsonrpc", "2.0").put("id", 1)
                .put("method", "tools/call")
                .put("params", new JSONObject().put("name", "brain_context_for_files")
                        .put("arguments", new JSONObject().put("paths", paths)));
        JSONObject response = new JSONObject(http.postChecked(baseUrl + "/mcp", auth, JSON, request.toString()));
        if (!"2.0".equals(response.optString("jsonrpc")) || response.optInt("id", -1) != 1) {
            throw new IOException("Ungültige MCP-Antwortkennung");
        }
        if (response.has("error")) throw new IOException("MCP-Fehler: " + response.getJSONObject("error").optString("message"));
        JSONObject result = response.optJSONObject("result");
        if (result == null) throw new IOException("Ungültige MCP-Antwort");
        JSONArray content = result.optJSONArray("content");
        if (content == null) throw new IOException("MCP-Antwort ohne Inhalt");
        StringBuilder text = new StringBuilder();
        for (Object item : content) {
            if (item instanceof JSONObject part && "text".equals(part.optString("type"))) {
                if (!text.isEmpty()) text.append('\n');
                text.append(part.getString("text"));
            }
        }
        if (text.isEmpty()) throw new IOException("MCP-Antwort ohne Textinhalt");
        return cap((result.optBoolean("isError") ? "company-brain meldet: " : "") + text);
    }
}
