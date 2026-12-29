package com.actor.work.backlog;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record JiraImportRequest(
        @NotNull UUID connectionId,
        String jql,
        Integer maxResults
) {}
