package com.actor.work.task;

import com.actor.work.task.TaskColumn;
import com.actor.work.task.TaskPriority;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record UpdateTaskRequest(
        @Size(max = 255) String title,
        String description,
        TaskPriority priority,
        TaskColumn column,
        Integer velocity,
        UUID documentId,
        Boolean clearDocument) {}
