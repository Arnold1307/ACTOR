package com.actor.integration.vcs;

public record GitHubWorkflowStep(
        int number,
        String name,
        String status,
        String conclusion,
        Long durationMs
) {}
