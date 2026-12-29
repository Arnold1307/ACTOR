package com.actor.integration.harness;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateHarnessProposalRequest(
        @NotNull UUID connectionId,
        @NotNull @Valid HarnessCatalog catalog,
        @NotBlank @Size(max = 120) String title,
        @NotBlank @Size(max = 4000) String description
) {}
