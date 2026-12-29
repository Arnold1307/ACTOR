package com.actor.integration.mcp;

import com.actor.shared.service.EncryptionService;
import okhttp3.OkHttpClient;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Executes tool calls against external services (GitHub, GitLab, JIRA, Obsidian, Custom,
 * company-mcp, company-brain). Called by the LLM client when the model emits a tool call.
 *
 * <p>Each provider lives in its own {@link McpToolProvider}; this class only resolves the
 * connection, decrypts its token and routes by tool-name prefix.
 */
@Service
public class McpToolExecutor {

    private static final Logger log = LoggerFactory.getLogger(McpToolExecutor.class);

    private final EncryptionService encryptionService;
    private final McpToolProvider github;
    private final McpToolProvider gitlab;
    private final McpToolProvider jira;
    private final McpToolProvider obsidian;
    private final McpToolProvider custom;
    private final McpToolProvider companyMcp;
    private final McpToolProvider companyBrain;

    public McpToolExecutor(EncryptionService encryptionService) {
        this.encryptionService = encryptionService;
        McpHttp http = new McpHttp(new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build());
        this.github = new GitHubMcpTools(http);
        this.gitlab = new GitLabMcpTools(http);
        this.jira = new JiraMcpTools(http);
        this.obsidian = new ObsidianMcpTools(http);
        this.custom = new CustomMcpTools(http);
        this.companyMcp = new CompanyMcpTools(http);
        this.companyBrain = new CompanyBrainMcpTools(http);
    }

    /**
     * Build tool definitions for all given connections.
     * Tools are prefixed with the provider name for routing in {@link #execute}.
     */
    public List<McpToolDefinition> buildDefinitions(List<McpConnection> connections) {
        List<McpToolDefinition> defs = new ArrayList<>();
        for (McpConnection conn : connections) {
            defs.addAll(providerFor(conn.getProvider()).definitions(conn));
        }
        return defs;
    }

    public String execute(String toolName, String inputJson, List<McpConnection> connections) {
        McpProvider provider = inferProvider(toolName);
        if (provider == null) return "Unbekanntes Tool: " + toolName;

        McpConnection conn = connections.stream()
                .filter(c -> c.getProvider() == provider && c.isActive())
                .findFirst().orElse(null);
        if (conn == null) return "Keine aktive Verbindung für Provider: " + provider;

        String token;
        try {
            token = encryptionService.decrypt(conn.getPersonalToken());
        } catch (Exception e) {
            log.warn("Failed to decrypt token for connection {}: {}", conn.getId(), e.getMessage());
            return "Token-Entschlüsselung fehlgeschlagen.";
        }

        try {
            return providerFor(provider).execute(toolName, parseJson(inputJson), conn.getServerUrl(), token);
        } catch (Exception e) {
            log.warn("Tool execution failed for {}: {}", toolName, e.getMessage());
            return "Tool-Ausführung fehlgeschlagen: " + e.getMessage();
        }
    }

    /** Exhaustive on purpose: a new {@link McpProvider} must not compile without its tools. */
    private McpToolProvider providerFor(McpProvider provider) {
        return switch (provider) {
            case GITHUB -> github;
            case GITLAB -> gitlab;
            case JIRA -> jira;
            case OBSIDIAN -> obsidian;
            case CUSTOM -> custom;
            case COMPANY_MCP -> companyMcp;
            case COMPANY_BRAIN -> companyBrain;
        };
    }

    private static McpProvider inferProvider(String toolName) {
        if (toolName.startsWith("github_")) return McpProvider.GITHUB;
        if (toolName.startsWith("gitlab_")) return McpProvider.GITLAB;
        if (toolName.startsWith("jira_")) return McpProvider.JIRA;
        if (toolName.startsWith("obsidian_")) return McpProvider.OBSIDIAN;
        if (toolName.startsWith("custom_")) return McpProvider.CUSTOM;
        if (toolName.startsWith("company_")) return McpProvider.COMPANY_MCP;   // incl. legacy company_mcp_*
        if (toolName.startsWith("brain_")) return McpProvider.COMPANY_BRAIN;
        return null;
    }

    private static JSONObject parseJson(String json) {
        try { return new JSONObject(json); } catch (Exception e) { return new JSONObject(); }
    }
}
