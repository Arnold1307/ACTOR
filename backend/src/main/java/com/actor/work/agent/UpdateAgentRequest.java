package com.actor.work.agent;

public record UpdateAgentRequest(String name, String systemPrompt, String description, String model, Boolean isActive) {}
