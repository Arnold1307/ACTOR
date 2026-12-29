package com.actor.shared.health;

public record HealthStatusDto(boolean backendOk, boolean dbOk, boolean llmConfigured) {}
