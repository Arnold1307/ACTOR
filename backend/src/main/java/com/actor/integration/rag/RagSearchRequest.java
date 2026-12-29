package com.actor.integration.rag;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record RagSearchRequest(@NotBlank String query, @NotNull UUID teamId, Integer limit) {
    public RagSearchRequest {
        if (limit == null) limit = 5;
    }
}
