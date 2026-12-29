package com.actor.integration.harness;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record HarnessDefinition(
        @NotBlank @Size(max = 80) String id,
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 1000) String description,
        @NotBlank @Size(max = 80) String category,
        @NotBlank @Size(max = 120) String runner,
        @NotBlank @Size(max = 300) String sourceUrl,
        @Size(max = 8) List<HarnessCapability> capabilities,
        @Size(max = 20) List<@NotBlank @Size(max = 80) String> languages,
        @Size(max = 20) List<@NotBlank @Size(max = 200) String> artifacts,
        @Size(max = 20) List<@NotBlank @Size(max = 200) String> limitations
) {
    public HarnessDefinition {
        capabilities = capabilities == null ? List.of() : List.copyOf(capabilities);
        languages = languages == null ? List.of() : List.copyOf(languages);
        artifacts = artifacts == null ? List.of() : List.copyOf(artifacts);
        limitations = limitations == null ? List.of() : List.copyOf(limitations);
    }
}
