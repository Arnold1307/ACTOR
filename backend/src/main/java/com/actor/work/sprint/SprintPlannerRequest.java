package com.actor.work.sprint;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record SprintPlannerRequest(
        @NotBlank String goal,
        @Min(1) int capacityPoints
) {}
