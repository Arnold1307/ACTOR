package com.actor.work.agent;

public record FileSummaryItem(
        String path,
        String changeType,
        String description
) {}
