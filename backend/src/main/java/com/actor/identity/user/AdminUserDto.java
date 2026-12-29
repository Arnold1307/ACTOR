package com.actor.identity.user;

import java.util.List;
import java.util.UUID;

public record AdminUserDto(
    UUID id,
    String email,
    String username,
    UserRole role,
    String logoUrl,
    boolean hasLlmKey,
    String llmModel,
    String llmBaseUrl,
    List<String> teamNames
) {}
