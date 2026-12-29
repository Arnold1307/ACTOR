package com.actor.work.task;

import com.actor.work.agent.AgentRole;
import com.actor.work.task.CommentAuthorType;

import java.time.Instant;
import java.util.UUID;

public record TaskCommentDto(
        UUID id,
        UUID taskId,
        String content,
        CommentAuthorType authorType,
        String authorUsername,
        String agentName,
        AgentRole agentRole,
        Instant createdAt) {}
