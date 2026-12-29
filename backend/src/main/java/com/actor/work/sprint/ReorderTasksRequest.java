package com.actor.work.sprint;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public record ReorderTasksRequest(@NotNull List<UUID> taskIds) {}
