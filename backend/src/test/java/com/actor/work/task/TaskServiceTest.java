package com.actor.work.task;

import com.actor.collaboration.document.DocumentRepository;
import com.actor.identity.user.User;
import com.actor.identity.user.UserRepository;
import com.actor.integration.rag.RagIndexingService;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.mapper.DtoMapper;
import com.actor.team.Team;
import com.actor.work.agent.AgentMessageService;
import com.actor.work.agent.CoderAgentService;
import com.actor.work.agent.KnowledgeBaseService;
import com.actor.work.agent.AgentRepository;
import com.actor.work.sprint.Sprint;
import com.actor.work.sprint.SprintRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock TaskRepository taskRepository;
    @Mock TaskCommentRepository commentRepository;
    @Mock AgentRepository agentRepository;
    @Mock UserRepository userRepository;
    @Mock DocumentRepository documentRepository;
    @Mock AgentMessageService agentMessageService;
    @Mock CoderAgentService coderAgentService;
    @Mock KnowledgeBaseService knowledgeBaseService;
    @Mock RagIndexingService ragIndexingService;
    @Mock DtoMapper mapper;
    @Mock SprintRepository sprintRepository;

    TaskService taskService;

    UUID taskId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        taskService = new TaskService(
                taskRepository, commentRepository, agentRepository, userRepository,
                documentRepository, agentMessageService, coderAgentService,
                knowledgeBaseService, ragIndexingService, mapper, null, null, sprintRepository);
    }

    // ── create ────────────────────────────────────────────────────────────────

    @Test
    void create_setsSprintWhenSprintIdProvided() {
        UUID teamId = UUID.randomUUID();
        Team team = new Team();
        team.setId(teamId);

        UUID sprintId = UUID.randomUUID();
        Sprint sprint = new Sprint();
        sprint.setId(sprintId);
        sprint.setTeam(team);

        when(sprintRepository.findById(sprintId)).thenReturn(Optional.of(sprint));
        when(agentRepository.findByRole(any())).thenReturn(Optional.empty());
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
            Task t = inv.getArgument(0);
            t.setId(taskId);
            return t;
        });
        TaskDto expectedDto = buildTaskDto(taskId);
        when(mapper.toTaskDto(any(Task.class))).thenReturn(expectedDto);

        CreateTaskRequest req = new CreateTaskRequest(
                "Sprint Task", "Description", TaskPriority.HIGH, TaskColumn.ANALYST, sprintId);

        TaskDto result = taskService.create(req);

        assertThat(result).isEqualTo(expectedDto);
        verify(sprintRepository).findById(sprintId);
        verify(taskRepository).save(argThat(saved -> sprint.equals(saved.getSprint())));
        verify(ragIndexingService).indexTaskAsync(taskId, "Sprint Task\nDescription", teamId);
    }

    @Test
    void create_throwsWhenSprintNotFound() {
        UUID sprintId = UUID.randomUUID();
        when(sprintRepository.findById(sprintId)).thenReturn(Optional.empty());

        CreateTaskRequest req = new CreateTaskRequest(
                "Sprint Task", "Description", TaskPriority.MEDIUM, TaskColumn.ANALYST, sprintId);

        assertThatThrownBy(() -> taskService.create(req))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(taskRepository, never()).save(any(Task.class));
    }

    // ── addWatcher ─────────────────────────────────────────────────────────────

    @Test
    void addWatcher_addsUserToTaskWatchers() {
        // Arrange
        Task task = buildTask(taskId);
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));

        UUID userId = UUID.randomUUID();
        User user = buildUser(userId, "watcher");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        TaskDto expectedDto = buildTaskDto(taskId);
        when(mapper.toTaskDto(any(Task.class))).thenReturn(expectedDto);

        // Act
        TaskDto result = taskService.addWatcher(taskId, userId);

        // Assert
        assertThat(result).isNotNull();
        assertThat(task.getWatchers()).contains(user);
        verify(taskRepository).save(any(Task.class));
    }

    @Test
    void addWatcher_throwsWhenTaskNotFound() {
        UUID userId = UUID.randomUUID();
        when(taskRepository.findById(taskId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskService.addWatcher(taskId, userId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void addWatcher_throwsWhenUserNotFound() {
        Task task = buildTask(taskId);
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));

        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskService.addWatcher(taskId, userId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ── removeWatcher ──────────────────────────────────────────────────────────

    @Test
    void removeWatcher_removesUserFromTaskWatchers() {
        // Arrange
        UUID userId = UUID.randomUUID();
        User user = buildUser(userId, "watcher");

        Task task = buildTask(taskId);
        task.getWatchers().add(user);
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        TaskDto expectedDto = buildTaskDto(taskId);
        when(mapper.toTaskDto(any(Task.class))).thenReturn(expectedDto);

        // Act
        TaskDto result = taskService.removeWatcher(taskId, userId);

        // Assert
        assertThat(result).isNotNull();
        assertThat(task.getWatchers()).doesNotContain(user);
        verify(taskRepository).save(any(Task.class));
    }

    // ── assign ────────────────────────────────────────────────────────────────

    @Test
    void assign_setsAssigneeOnTask() {
        // Arrange
        Task task = buildTask(taskId);
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));

        UUID userId = UUID.randomUUID();
        User assignee = buildUser(userId, "assignee");
        when(userRepository.findById(userId)).thenReturn(Optional.of(assignee));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        TaskDto expectedDto = buildTaskDto(taskId);
        when(mapper.toTaskDto(any(Task.class))).thenReturn(expectedDto);

        AssignTaskRequest req = new AssignTaskRequest(userId);

        // Act
        TaskDto result = taskService.assign(taskId, req);

        // Assert
        assertThat(result).isNotNull();
        assertThat(task.getAssignee()).isEqualTo(assignee);
        verify(taskRepository).save(any(Task.class));
    }

    @Test
    void assign_throwsWhenUserNotFound() {
        Task task = buildTask(taskId);
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));

        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        AssignTaskRequest req = new AssignTaskRequest(userId);

        assertThatThrownBy(() -> taskService.assign(taskId, req))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ── unassign ──────────────────────────────────────────────────────────────

    @Test
    void unassign_clearsAssigneeOnTask() {
        // Arrange
        UUID userId = UUID.randomUUID();
        User assignee = buildUser(userId, "assignee");

        Task task = buildTask(taskId);
        task.setAssignee(assignee);
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        TaskDto expectedDto = buildTaskDto(taskId);
        when(mapper.toTaskDto(any(Task.class))).thenReturn(expectedDto);

        // Act
        TaskDto result = taskService.unassign(taskId);

        // Assert
        assertThat(result).isNotNull();
        assertThat(task.getAssignee()).isNull();
        verify(taskRepository).save(any(Task.class));
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private Task buildTask(UUID id) {
        Task task = new Task();
        task.setId(id);
        task.setTitle("Test Task");
        task.setColumn(TaskColumn.REQUIREMENT_ENGINEER);
        task.setWatchers(new HashSet<>());
        return task;
    }

    private User buildUser(UUID id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setEmail(username + "@test.com");
        return user;
    }

    private TaskDto buildTaskDto(UUID id) {
        return new TaskDto(id, "Test Task", null, TaskPriority.MEDIUM,
                TaskColumn.REQUIREMENT_ENGINEER, null, null, null, null, null,
                List.of(), null, null, null, null, List.of(), null, null);
    }
}
