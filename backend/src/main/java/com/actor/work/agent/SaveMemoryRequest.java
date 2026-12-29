package com.actor.work.agent;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record SaveMemoryRequest(
        @NotNull AgentRole agentRole,
        @NotBlank @Size(max = 2000) String summary,
        UUID sourceTaskId
) {}
