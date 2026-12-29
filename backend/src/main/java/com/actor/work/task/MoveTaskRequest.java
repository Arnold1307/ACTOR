package com.actor.work.task;

import com.actor.work.task.TaskColumn;
import jakarta.validation.constraints.NotNull;

public record MoveTaskRequest(@NotNull TaskColumn column) {}
