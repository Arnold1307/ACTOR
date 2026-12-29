package com.actor.work.sprint;

import com.actor.work.sprint.SprintStatus;
import com.actor.work.task.TaskDto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record SprintDto(
        UUID id,
        UUID teamId,
        String name,
        String goal,
        LocalDate startDate,
        LocalDate endDate,
        SprintStatus status,
        List<TaskDto> tasks) {}
