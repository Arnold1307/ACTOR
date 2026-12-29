package com.actor.integration.mcp;

import okhttp3.HttpUrl;
import org.json.JSONObject;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

import static com.actor.integration.mcp.McpHttp.cap;

/** A single generic HTTP tool against a user-configured server. */
final class CustomMcpTools implements McpToolProvider {

    private static final String JSON = "application/json";

    private final McpHttp http;

    CustomMcpTools(McpHttp http) {
        this.http = http;
    }

    @Override
    public List<McpToolDefinition> definitions(McpConnection connection) {
        return List.of(
                new McpToolDefinition("custom_request",
                        "HTTP-Anfrage an " + connection.getName(),
                        """
                        {"type":"object","properties":{"path":{"type":"string","description":"URL-Pfad"},"method":{"type":"string","enum":["GET","POST","PUT"],"default":"GET"},"body":{"type":"string","description":"Request Body (JSON)"}},"required":["path"]}""")
        );
    }

    @Override
    public String execute(String toolName, JSONObject input, String serverUrl, String token) throws IOException {
        if (McpHttp.isBlank(serverUrl)) return "Keine Custom-URL konfiguriert.";
        String method = input.optString("method", "GET").toUpperCase(Locale.ROOT);
        String path = input.optString("path", "/");
        String url = resolveOnConfiguredServer(McpHttp.trimTrailingSlashes(serverUrl), path);
        if (url == null) return "Ungültiger Pfad: " + path;
        String auth = McpHttp.bearerOrNull(token);
        String body = input.optString("body", "");

        return switch (method) {
            case "GET" -> cap(http.get(url, auth, JSON));
            case "POST" -> cap(http.post(url, auth, JSON, body));
            case "PUT" -> cap(http.put(url, auth, JSON, body));
            default -> "Nicht unterstützte Methode: " + method;
        };
    }

    /**
     * The path comes from the LLM. It must stay on the configured server, otherwise the
     * connection's bearer token would be sent to an arbitrary host (e.g. {@code "@evil.example/"}).
     *
     * @return the absolute URL, or {@code null} if the path is not a plain absolute path on that server
     */
    static String resolveOnConfiguredServer(String baseUrl, String path) {
        if (path == null || !path.startsWith("/") || path.startsWith("//") || path.contains("\\")) return null;
        String pathOnly = path.split("[?#]", 2)[0];
        for (String segment : pathOnly.split("/")) {
            String s = segment.toLowerCase(Locale.ROOT);
            if (s.equals(".") || s.equals("..") || s.contains("%2e") || s.contains("%2f")) return null;
        }
        HttpUrl base = HttpUrl.parse(baseUrl);
        HttpUrl target = HttpUrl.parse(baseUrl + path);
        if (base == null || target == null) return null;
        boolean sameOrigin = base.scheme().equals(target.scheme())
                && base.host().equals(target.host())
                && base.port() == target.port();
        return sameOrigin ? target.toString() : null;
    }
}
