package com.actor.work.agent;

import java.time.Instant;
import java.util.UUID;

public record AgentNotificationDto(
        UUID id,
        UUID taskId,
        String taskTitle,
        AgentRole agentRole,
        String message,
        boolean read,
        Instant createdAt
) {}
