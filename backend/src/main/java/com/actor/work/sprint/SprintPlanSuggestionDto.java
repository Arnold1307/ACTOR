package com.actor.work.sprint;

import java.util.List;
import java.util.UUID;

public record SprintPlanSuggestionDto(
        String recommendation,
        List<UUID> selectedTaskIds,
        int totalEstimatedPoints,
        List<String> warnings
) {}
