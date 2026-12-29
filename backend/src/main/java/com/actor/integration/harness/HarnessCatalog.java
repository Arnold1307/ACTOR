package com.actor.integration.harness;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record HarnessCatalog(
        int schemaVersion,
        @NotEmpty List<@Valid HarnessDefinition> harnesses
) {
    public HarnessCatalog {
        harnesses = harnesses == null ? List.of() : List.copyOf(harnesses);
    }
}
