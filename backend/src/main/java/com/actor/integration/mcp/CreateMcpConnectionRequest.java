package com.actor.integration.mcp;

import com.actor.integration.mcp.McpProvider;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateMcpConnectionRequest(
        @NotNull McpProvider provider,
        @NotBlank String name,
        String serverUrl,
        @NotBlank String personalToken) {}
