package com.actor.integration.vcs;

public record GitHubWorkflowRun(
        long id,
        String title,
        String status,
        String conclusion,
        String event,
        String branch,
        String headSha,
        String htmlUrl,
        String createdAt,
        Long durationMs
) {}
