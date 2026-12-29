package com.actor.identity.user;

import com.actor.identity.user.UserRole;

import java.util.UUID;

public record UserDto(UUID id, String email, String username, UserRole role, String logoUrl, boolean hasLlmKey, String llmModel, String llmBaseUrl) {}
