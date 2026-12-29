package com.actor.integration.vcs;

import java.util.List;

public record GitHubWorkflowJob(
        long id,
        String name,
        String status,
        String conclusion,
        Long durationMs,
        List<GitHubWorkflowStep> steps
) {
    public GitHubWorkflowJob {
        steps = steps == null ? List.of() : List.copyOf(steps);
    }
}
