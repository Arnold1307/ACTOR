package com.actor.work.task;

import com.actor.work.task.TaskColumn;
import com.actor.work.task.TaskPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateTaskRequest(
        @NotBlank @Size(max = 255) String title,
        String description,
        @NotNull TaskPriority priority,
        @NotNull TaskColumn column,
        UUID sprintId) {}
