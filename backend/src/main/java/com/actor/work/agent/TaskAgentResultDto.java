package com.actor.work.agent;

import java.time.Instant;
import java.util.UUID;

public record TaskAgentResultDto(
        UUID id,
        UUID taskId,
        AgentRole agentRole,
        AgentResultType resultType,
        String textContent,
        Object metadata,
        Instant createdAt,
        Instant updatedAt
) {}
