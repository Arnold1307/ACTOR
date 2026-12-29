package com.actor.shared.mapper;

import com.actor.work.agent.Agent;
import com.actor.work.agent.AgentRole;
import com.actor.work.task.Task;
import com.actor.work.task.TaskColumn;
import com.actor.work.task.TaskComment;
import com.actor.work.sprint.Sprint;
import com.actor.integration.vcs.VcsConnection;
import com.actor.integration.mcp.McpConnection;
import com.actor.work.agent.AgentDto;
import com.actor.integration.mcp.McpConnectionDto;
import com.actor.work.sprint.SprintDto;
import com.actor.work.task.TaskCommentDto;
import com.actor.work.task.TaskDto;
import com.actor.work.task.TaskWatcherDto;
import com.actor.integration.vcs.VcsConnectionDto;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class DtoMapper {

    public AgentDto toAgentDto(Agent agent) {
        return new AgentDto(agent.getId(), agent.getName(), agent.getRole(),
                agent.getDescription(), agent.getModel(), agent.isActive(), agent.getSystemPrompt());
    }

    public TaskDto toTaskDto(Task task) {
        List<TaskWatcherDto> watchers = task.getWatchers() != null
                ? task.getWatchers().stream()
                        .map(w -> new TaskWatcherDto(w.getId(), w.getUsername()))
                        .sorted(java.util.Comparator.comparing(TaskWatcherDto::username))
                        .toList()
                : List.of();
        return new TaskDto(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getPriority(),
                task.getColumn(),
                task.getSprint() != null ? task.getSprint().getId() : null,
                task.getBacklog() != null ? task.getBacklog().getId() : null,
                task.getAssignee() != null ? task.getAssignee().getId() : null,
                task.getAssignee() != null ? task.getAssignee().getUsername() : null,
                task.getSelectedAgent() != null ? toAgentDto(task.getSelectedAgent()) : null,
                task.getComments() != null ? task.getComments().stream().map(this::toTaskCommentDto).toList() : List.of(),
                task.getCreatedAt(),
                task.getUpdatedAt(),
                task.getDocument() != null ? task.getDocument().getId() : null,
                task.getDocument() != null ? task.getDocument().getTitle() : null,
                watchers,
                task.getVelocity(),
                task.getPosition(),
                task.isDesignApproved(),
                task.getParent() != null ? task.getParent().getId() : null
        );
    }

    public TaskCommentDto toTaskCommentDto(TaskComment comment) {
        return new TaskCommentDto(
                comment.getId(),
                comment.getTask().getId(),
                comment.getContent(),
                comment.getAuthorType(),
                comment.getAuthor() != null ? comment.getAuthor().getUsername() : null,
                comment.getAgent() != null ? comment.getAgent().getName() : null,
                comment.getAgent() != null ? comment.getAgent().getRole() : null,
                comment.getCreatedAt()
        );
    }

    public SprintDto toSprintDto(Sprint sprint) {
        return new SprintDto(
                sprint.getId(),
                sprint.getTeam().getId(),
                sprint.getName(),
                sprint.getGoal(),
                sprint.getStartDate(),
                sprint.getEndDate(),
                sprint.getStatus(),
                sprint.getTasks() != null ? sprint.getTasks().stream().map(this::toTaskDto).toList() : List.of()
        );
    }

    public VcsConnectionDto toVcsConnectionDto(VcsConnection conn) {
        return new VcsConnectionDto(conn.getId(), conn.getTeam().getId(), conn.getProvider(),
                conn.getName(), conn.getRepoUrl(), conn.getDefaultBranch(), conn.isActive());
    }

    public McpConnectionDto toMcpConnectionDto(McpConnection conn) {
        return new McpConnectionDto(conn.getId(), conn.getTeam().getId(), conn.getProvider(),
                conn.getName(), conn.getServerUrl(), conn.isActive(),
                conn.getLastTestedAt(), conn.getLastTestOk());
    }

    public AgentRole toAgentRole(TaskColumn column) {
        if (column == TaskColumn.FINISH) {
            throw new IllegalArgumentException("FINISH column has no corresponding AgentRole");
        }
        return AgentRole.valueOf(column.name());
    }
}
