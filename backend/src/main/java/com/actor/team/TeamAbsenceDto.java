package com.actor.team;

import java.time.LocalDate;
import java.util.UUID;

public record TeamAbsenceDto(UUID id, UUID userId, String username, LocalDate startDate, LocalDate endDate, String reason) {}
