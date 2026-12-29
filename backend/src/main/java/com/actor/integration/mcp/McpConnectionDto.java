package com.actor.integration.mcp;

import com.actor.integration.mcp.McpProvider;

import java.time.Instant;
import java.util.UUID;

public record McpConnectionDto(UUID id, UUID teamId, McpProvider provider, String name, String serverUrl,
                                boolean active, Instant lastTestedAt, Boolean lastTestOk) {}
