package com.actor.work.task;

import com.actor.work.agent.AgentDto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TaskDto(
        UUID id,
        String title,
        String description,
        TaskPriority priority,
        TaskColumn column,
        UUID sprintId,
        UUID backlogId,
        UUID assigneeId,
        String assigneeUsername,
        AgentDto selectedAgent,
        List<TaskCommentDto> comments,
        Instant createdAt,
        Instant updatedAt,
        UUID documentId,
        String documentTitle,
        List<TaskWatcherDto> watchers,
        Integer velocity,
        Integer position,
        Boolean designApproved,
        UUID parentTaskId
) {
    public TaskDto(
            UUID id,
            String title,
            String description,
            TaskPriority priority,
            TaskColumn column,
            UUID sprintId,
            UUID backlogId,
            UUID assigneeId,
            String assigneeUsername,
            AgentDto selectedAgent,
            List<TaskCommentDto> comments,
            Instant createdAt,
            Instant updatedAt,
            UUID documentId,
            String documentTitle,
            List<TaskWatcherDto> watchers,
            Integer velocity,
            Integer position
    ) {
        this(id, title, description, priority, column, sprintId, backlogId, assigneeId,
                assigneeUsername, selectedAgent, comments, createdAt, updatedAt,
                documentId, documentTitle, watchers, velocity, position, false, null);
    }
}
