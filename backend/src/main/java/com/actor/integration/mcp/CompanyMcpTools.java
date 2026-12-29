package com.actor.integration.mcp;

import org.json.JSONObject;

import java.io.IOException;
import java.util.List;

import static com.actor.integration.mcp.McpHttp.cap;
import static com.actor.integration.mcp.McpHttp.enc;

/**
 * Skills, prompts and team rules from company-mcp. Uses the REST API and falls back to a
 * JSON-RPC {@code tools/call} on {@code /mcp} when the REST call cannot be made.
 */
final class CompanyMcpTools implements McpToolProvider {

    private final McpHttp http;

    CompanyMcpTools(McpHttp http) {
        this.http = http;
    }

    @Override
    public List<McpToolDefinition> definitions(McpConnection connection) {
        return List.of(
                new McpToolDefinition("company_skill_search",
                        "Suche nach Skills, Prompts, Ressourcen und Team-Regeln in company-mcp",
                        """
                        {"type":"object","properties":{"query":{"type":"string","description":"Suchbegriff für Skills oder Regeln"},"type":{"type":"string","description":"Filter nach Typ z. B. PROMPT, RULE, TOOL, RESOURCE"}},"required":["query"]}"""),
                new McpToolDefinition("company_load_skill",
                        "Lädt den vollständigen Inhalt eines Skills oder einer Team-Regel aus company-mcp",
                        """
                        {"type":"object","properties":{"name":{"type":"string","description":"Eindeutiger Name oder Identifier des Skills"},"version":{"type":"string","description":"Optionale Versionsangabe"}},"required":["name"]}""")
        );
    }

    @Override
    public String execute(String toolName, JSONObject input, String serverUrl, String token) throws IOException {
        if (McpHttp.isBlank(serverUrl)) return "Keine company-mcp URL konfiguriert.";
        String baseUrl = McpHttp.trimTrailingSlashes(serverUrl);
        String auth = McpHttp.bearerOrNull(token);

        return switch (toolName) {
            case "company_skill_search", "company_mcp_skill_search" -> {
                String query = input.optString("query", "");
                String type = input.optString("type", "");
                String url = baseUrl + "/api/skills/search?query=" + enc(query)
                        + (type.isBlank() ? "" : "&type=" + enc(type));
                yield restOrRpc(url, baseUrl, auth, "skill_search", new JSONObject().put("query", query));
            }
            case "company_load_skill", "company_mcp_load_skill" -> {
                String name = input.optString("name", "");
                yield restOrRpc(baseUrl + "/api/skills/" + enc(name), baseUrl, auth,
                        "load_skill", new JSONObject().put("name", name));
            }
            default -> "Unbekanntes company-mcp-Tool: " + toolName;
        };
    }

    private String restOrRpc(String restUrl, String baseUrl, String auth,
                             String rpcTool, JSONObject rpcArguments) throws IOException {
        try {
            return cap(http.get(restUrl, auth, "application/json"));
        } catch (Exception e) {
            JSONObject rpc = new JSONObject()
                    .put("jsonrpc", "2.0")
                    .put("id", 1)
                    .put("method", "tools/call")
                    .put("params", new JSONObject().put("name", rpcTool).put("arguments", rpcArguments));
            return cap(http.post(baseUrl + "/mcp", auth, "application/json", rpc.toString()));
        }
    }
}
