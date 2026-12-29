package com.actor.work.task;

import java.time.Instant;
import java.util.UUID;

public record TaskTimeEntryDto(
        UUID id,
        UUID taskId,
        UUID userId,
        String username,
        Instant startAt,
        Instant endAt,
        long durationSeconds,
        boolean active
) {}
