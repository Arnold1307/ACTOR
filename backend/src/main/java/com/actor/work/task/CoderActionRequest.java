package com.actor.work.task;

import java.util.List;
import java.util.UUID;

public record CoderActionRequest(
        UUID vcsConnectionId,
        String branchName,
        String projectPath,
        String message,
        List<UUID> documentIds) {}
