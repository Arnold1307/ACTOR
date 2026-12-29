package com.actor.identity.user;

public record UpdateLlmSettingsRequest(String apiKey, String model, String baseUrl) {}
