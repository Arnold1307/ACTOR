package com.actor.work.agent;

import com.actor.work.agent.AgentRole;

import java.util.UUID;

public record AgentDto(UUID id, String name, AgentRole role, String description, String model, boolean active, String systemPrompt) {}
