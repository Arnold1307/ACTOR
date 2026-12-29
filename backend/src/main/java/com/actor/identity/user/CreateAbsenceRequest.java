package com.actor.identity.user;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record CreateAbsenceRequest(
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        String reason
) {}
