package com.actor.identity.user;

public record SetLlmSettingsRequest(String llmBaseUrl, String apiKey, String llmModel) {}
