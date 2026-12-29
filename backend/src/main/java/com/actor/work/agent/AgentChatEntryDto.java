package com.actor.work.agent;

import java.time.Instant;
import java.util.UUID;

public record AgentChatEntryDto(
        UUID id,
        String content,
        boolean fromAgent,
        String source,      // "NOTIFICATION" | "CHAT"
        String agentRole,   // nullable
        UUID taskId,        // nullable
        String taskTitle,   // nullable
        boolean read,
        Instant createdAt
) {}
