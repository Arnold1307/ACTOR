package com.actor.work.spec;

import com.actor.work.task.TaskColumn;
import com.actor.work.task.TaskPriority;
import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

public record FactorySpecImportRequest(
        UUID teamId,
        UUID backlogId,
        UUID sprintId,
        @NotBlank(message = "Markdown content must not be blank")
        String markdown,
        TaskPriority priority,
        TaskColumn column
) {}
