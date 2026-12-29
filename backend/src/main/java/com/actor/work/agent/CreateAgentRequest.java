package com.actor.work.agent;

import com.actor.work.agent.AgentRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateAgentRequest(
        @NotBlank String name,
        @NotNull AgentRole role,
        @NotBlank String systemPrompt,
        String description,
        String model) {}
