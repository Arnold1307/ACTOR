package com.actor.work.agent;

public record ChangedFile(
        String path,
        String changeType
) {}
