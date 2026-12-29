package com.actor.work.agent;

import java.time.Instant;
import java.util.UUID;

public record AgentMemoryDto(
        UUID id,
        UUID teamId,
        AgentRole agentRole,
        String summary,
        UUID sourceTaskId,
        String sourceTaskTitle,
        boolean pinned,
        Instant createdAt
) {}
