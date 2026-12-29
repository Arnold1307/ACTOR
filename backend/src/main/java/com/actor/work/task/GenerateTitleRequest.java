package com.actor.work.task;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GenerateTitleRequest(
        @NotBlank @Size(max = 4000) String description
) {}
