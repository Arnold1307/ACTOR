package com.actor.work.sprint;

import com.actor.work.sprint.SprintStatus;
import jakarta.validation.constraints.NotNull;

public record SprintStatusRequest(@NotNull SprintStatus status) {}
