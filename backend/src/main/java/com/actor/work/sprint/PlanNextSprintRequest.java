package com.actor.work.sprint;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record PlanNextSprintRequest(
        @NotBlank @Size(max = 100) String name,
        String goal,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @NotNull List<UUID> taskIds
) {}
