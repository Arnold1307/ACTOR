package com.actor.work.sprint;

import com.actor.work.task.TaskDto;

import java.util.List;
import java.util.UUID;

public record SprintPlanningDto(
        UUID completedSprintId,
        String completedSprintName,
        List<TaskDto> backlogTasks,
        List<TaskDto> suggestedTasks
) {}
