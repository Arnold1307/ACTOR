package com.actor.work.backlog;

import com.actor.work.task.TaskColumn;
import com.actor.work.task.TaskPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateBacklogTaskRequest(
        @Size(max = 255) String title,
        @NotBlank String description,
        TaskPriority priority,
        TaskColumn column,
        UUID documentId,
        Integer velocity) {}
