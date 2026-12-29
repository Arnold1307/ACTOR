package com.actor.work.agent;

import jakarta.validation.constraints.NotBlank;

import java.util.List;
import java.util.UUID;

public record AgentChatRequest(
        @NotBlank String content,
        List<UUID> documentIds,
        UUID taskId
) {}
