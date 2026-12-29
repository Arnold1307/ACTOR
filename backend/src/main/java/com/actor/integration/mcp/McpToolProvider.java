package com.actor.integration.mcp;

import org.json.JSONObject;

import java.io.IOException;
import java.util.List;

/** Tool catalogue and execution for one {@link McpProvider}. */
interface McpToolProvider {

    List<McpToolDefinition> definitions(McpConnection connection);

    /**
     * @param serverUrl the connection's configured server or repository URL (may be blank)
     * @param token     the decrypted personal token
     * @return a human-readable result for the LLM, capped to {@link McpHttp#MAX_RESULT_CHARS}
     */
    String execute(String toolName, JSONObject input, String serverUrl, String token) throws IOException;
}
