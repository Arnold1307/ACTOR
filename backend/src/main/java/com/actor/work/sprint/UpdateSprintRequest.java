package com.actor.work.sprint;

import java.time.LocalDate;

public record UpdateSprintRequest(String name, String goal, LocalDate startDate, LocalDate endDate) {}
