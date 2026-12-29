package com.actor.identity.user;

import java.time.LocalDate;
import java.util.UUID;

public record UserAbsenceDto(UUID id, LocalDate startDate, LocalDate endDate, String reason) {}
