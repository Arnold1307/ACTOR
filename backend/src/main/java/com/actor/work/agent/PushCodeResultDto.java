package com.actor.work.agent;

public record PushCodeResultDto(
        String branchName,
        String branchUrl,
        String provider,
        TaskAgentResultDto agentResult
) {}
