package com.actor.work.task;

import com.actor.work.agent.Agent;
import com.actor.work.agent.AgentRepository;
import com.actor.work.agent.AgentMessageService;
import com.actor.work.agent.CoderAgentService;
import com.actor.work.agent.KnowledgeBaseService;
import com.actor.work.agent.KnowledgeBaseResultDto;
import com.actor.collaboration.document.DocumentRepository;
import com.actor.identity.user.User;
import com.actor.identity.user.UserRepository;
import com.actor.integration.rag.RagIndexingService;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.mapper.DtoMapper;
import com.actor.work.events.SdlcEventOutbox;
import com.actor.work.sprint.Sprint;
import com.actor.work.sprint.SprintRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final TaskCommentRepository commentRepository;
    private final AgentRepository agentRepository;
    private final UserRepository userRepository;
    private final DocumentRepository documentRepository;
    private final AgentMessageService agentMessageService;
    private final CoderAgentService coderAgentService;
    private final KnowledgeBaseService knowledgeBaseService;
    private final RagIndexingService ragIndexingService;
    private final DtoMapper mapper;
    private final com.actor.work.agent.TaskAgentResultService agentResultService;
    private final SdlcEventOutbox eventOutbox;
    private final SprintRepository sprintRepository;

    public TaskService(TaskRepository taskRepository, TaskCommentRepository commentRepository,
                       AgentRepository agentRepository, UserRepository userRepository,
                       DocumentRepository documentRepository,
                       AgentMessageService agentMessageService, CoderAgentService coderAgentService,
                       KnowledgeBaseService knowledgeBaseService,
                       RagIndexingService ragIndexingService, DtoMapper mapper) {
        this(taskRepository, commentRepository, agentRepository, userRepository,
                documentRepository, agentMessageService, coderAgentService,
                knowledgeBaseService, ragIndexingService, mapper, null, null, null);
    }

    public TaskService(TaskRepository taskRepository, TaskCommentRepository commentRepository,
                       AgentRepository agentRepository, UserRepository userRepository,
                       DocumentRepository documentRepository,
                       AgentMessageService agentMessageService, CoderAgentService coderAgentService,
                       KnowledgeBaseService knowledgeBaseService,
                       RagIndexingService ragIndexingService, DtoMapper mapper,
                       com.actor.work.agent.TaskAgentResultService agentResultService) {
        this(taskRepository, commentRepository, agentRepository, userRepository,
                documentRepository, agentMessageService, coderAgentService,
                knowledgeBaseService, ragIndexingService, mapper, agentResultService, null, null);
    }

    public TaskService(TaskRepository taskRepository, TaskCommentRepository commentRepository,
                       AgentRepository agentRepository, UserRepository userRepository,
                       DocumentRepository documentRepository,
                       AgentMessageService agentMessageService, CoderAgentService coderAgentService,
                       KnowledgeBaseService knowledgeBaseService,
                       RagIndexingService ragIndexingService, DtoMapper mapper,
                       com.actor.work.agent.TaskAgentResultService agentResultService,
                       SdlcEventOutbox eventOutbox) {
        this(taskRepository, commentRepository, agentRepository, userRepository,
                documentRepository, agentMessageService, coderAgentService,
                knowledgeBaseService, ragIndexingService, mapper, agentResultService, eventOutbox, null);
    }

    @Autowired
    public TaskService(TaskRepository taskRepository, TaskCommentRepository commentRepository,
                       AgentRepository agentRepository, UserRepository userRepository,
                       DocumentRepository documentRepository,
                       AgentMessageService agentMessageService, CoderAgentService coderAgentService,
                       KnowledgeBaseService knowledgeBaseService,
                       RagIndexingService ragIndexingService, DtoMapper mapper,
                       com.actor.work.agent.TaskAgentResultService agentResultService,
                       SdlcEventOutbox eventOutbox,
                       SprintRepository sprintRepository) {
        this.taskRepository = taskRepository;
        this.commentRepository = commentRepository;
        this.agentRepository = agentRepository;
        this.userRepository = userRepository;
        this.documentRepository = documentRepository;
        this.agentMessageService = agentMessageService;
        this.coderAgentService = coderAgentService;
        this.knowledgeBaseService = knowledgeBaseService;
        this.ragIndexingService = ragIndexingService;
        this.mapper = mapper;
        this.agentResultService = agentResultService;
        this.eventOutbox = eventOutbox;
        this.sprintRepository = sprintRepository;
    }

    @Transactional
    public TaskDto create(CreateTaskRequest req) {
        DesignGate.requireNoDirectCoderEntry(req.column());
        Task task = new Task();
        task.setTitle(req.title());
        task.setDescription(req.description());
        task.setPriority(req.priority());
        task.setColumn(req.column());
        agentRepository.findByRole(mapper.toAgentRole(req.column()))
                .ifPresent(task::setSelectedAgent);
        if (req.sprintId() != null && sprintRepository != null) {
            Sprint sprint = sprintRepository.findById(req.sprintId())
                    .orElseThrow(() -> new ResourceNotFoundException("Sprint not found"));
            task.setSprint(sprint);
        }
        task = taskRepository.save(task);

        UUID teamId = resolveTeamId(task);
        if (teamId != null) {
            String content = task.getTitle();
            if (task.getDescription() != null) content += "\n" + task.getDescription();
            ragIndexingService.indexTaskAsync(task.getId(), content, teamId);
        }

        if (eventOutbox != null) {
            eventOutbox.enqueueTaskCreated(task.getId(), task.getTitle(), task.getColumn());
        }

        return mapper.toTaskDto(task);
    }

    @Transactional(readOnly = true)
    public TaskDto getById(UUID taskId) {
        return mapper.toTaskDto(findTask(taskId));
    }

    @Transactional
    public TaskDto update(UUID taskId, UpdateTaskRequest req) {
        Task task = findTask(taskId);
        boolean contentChanged = req.title() != null || req.description() != null;
        if (req.title() != null) task.setTitle(req.title());
        if (req.description() != null) task.setDescription(req.description());
        if (req.priority() != null) task.setPriority(req.priority());
        if (req.column() != null) {
            if (req.column() != task.getColumn()) requireDesignApproval(task, req.column());
            task.setColumn(req.column());
            agentRepository.findByRole(mapper.toAgentRole(req.column()))
                    .ifPresent(task::setSelectedAgent);
        }
        if (req.velocity() != null) task.setVelocity(req.velocity());
        if (Boolean.TRUE.equals(req.clearDocument())) {
            task.setDocument(null);
        } else if (req.documentId() != null) {
            documentRepository.findById(req.documentId()).ifPresent(task::setDocument);
        }
        task = taskRepository.save(task);

        if (contentChanged) {
            UUID teamId = resolveTeamId(task);
            if (teamId != null) {
                String content = task.getTitle();
                if (task.getDescription() != null) content += "\n" + task.getDescription();
                ragIndexingService.reindexTaskAsync(task.getId(), content, teamId);
            }
        }

        return mapper.toTaskDto(task);
    }

    @Transactional
    public void delete(UUID taskId) {
        taskRepository.delete(findTask(taskId));
    }

    @Transactional
    public TaskDto move(UUID taskId, MoveTaskRequest req) {
        Task task = findTask(taskId);
        requireDesignApproval(task, req.column());
        task.setColumn(req.column());
        agentRepository.findByRole(mapper.toAgentRole(req.column()))
                .ifPresent(task::setSelectedAgent);
        Task saved = taskRepository.save(task);
        if (eventOutbox != null && req.column() == TaskColumn.FINISH) {
            eventOutbox.enqueueTaskDone(saved.getId(), List.of(), null);
        }
        return mapper.toTaskDto(saved);
    }

    /** Gilt für jeden Weg nach CODER, nicht nur für das Verschieben auf dem Board. */
    private void requireDesignApproval(Task task, TaskColumn target) {
        if (target != TaskColumn.CODER || task.isDesignApproved()) return;
        boolean hasArchitectResult = agentResultService != null &&
                agentResultService.getForTaskAndRole(task.getId(), com.actor.work.agent.AgentRole.ARCHITECT) != null;
        if (!hasArchitectResult) throw DesignGate.missingApproval();
        task.setDesignApproved(true);
    }

    @Transactional
    public TaskDto approveDesign(UUID taskId) {
        Task task = findTask(taskId);
        task.setDesignApproved(true);
        return mapper.toTaskDto(taskRepository.save(task));
    }

    @Transactional
    public TaskDto approveMerge(UUID taskId, ApproveMergeRequest req, UUID approverId) {
        Task task = findTask(taskId);
        String approvedBy = approverId == null ? "actor" : userRepository.findById(approverId)
                .map(User::getEmail)
                .filter(e -> e != null && !e.isBlank())
                .orElse(approverId.toString());
        task.setColumn(TaskColumn.FINISH);
        Task saved = taskRepository.save(task);
        if (eventOutbox != null) {
            eventOutbox.enqueueMergeApproved(saved.getId(), req.mergeCommit(), approvedBy);
            eventOutbox.enqueueTaskDone(saved.getId(), req.commits(), req.mergeCommit());
        }
        return mapper.toTaskDto(saved);
    }

    @Transactional
    public TaskDto selectAgent(UUID taskId, SelectAgentRequest req) {
        Task task = findTask(taskId);
        Agent agent = agentRepository.findById(req.agentId())
                .orElseThrow(() -> new ResourceNotFoundException("Agent not found"));
        task.setSelectedAgent(agent);
        return mapper.toTaskDto(taskRepository.save(task));
    }

    @Transactional
    public TaskDto assign(UUID taskId, AssignTaskRequest req) {
        Task task = findTask(taskId);
        User assignee = userRepository.findById(req.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        task.setAssignee(assignee);
        return mapper.toTaskDto(taskRepository.save(task));
    }

    @Transactional
    public TaskDto unassign(UUID taskId) {
        Task task = findTask(taskId);
        task.setAssignee(null);
        return mapper.toTaskDto(taskRepository.save(task));
    }

    @Transactional
    public TaskDto addWatcher(UUID taskId, UUID userId) {
        Task task = findTask(taskId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        task.getWatchers().add(user);
        return mapper.toTaskDto(taskRepository.save(task));
    }

    @Transactional
    public TaskDto removeWatcher(UUID taskId, UUID userId) {
        Task task = findTask(taskId);
        task.getWatchers().removeIf(w -> w.getId().equals(userId));
        return mapper.toTaskDto(taskRepository.save(task));
    }

    @Transactional
    public TaskCommentDto addComment(UUID taskId, UUID userId, AddCommentRequest req) {
        Task task = findTask(taskId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        TaskComment comment = new TaskComment();
        comment.setTask(task);
        comment.setContent(req.content());
        comment.setAuthorType(CommentAuthorType.USER);
        comment.setAuthor(user);
        comment = commentRepository.save(comment);

        UUID teamId = resolveTeamId(task);
        if (teamId != null) {
            ragIndexingService.indexCommentAsync(comment.getId(), comment.getContent(), teamId);
        }

        return mapper.toTaskCommentDto(comment);
    }

    public com.actor.work.agent.TaskAgentResultDto sendAgentMessage(UUID taskId, String userMessage, java.util.List<java.util.UUID> documentIds, UUID userId) {
        return agentMessageService.processMessage(taskId, userMessage, documentIds, userId);
    }

    public CoderActionResultDto triggerCoderAction(UUID taskId, CoderActionRequest req, UUID userId) {
        return coderAgentService.executeCoderAction(taskId, req, userId);
    }

    public KnowledgeBaseResultDto triggerKnowledgeBaseAction(UUID taskId, UUID userId) {
        return knowledgeBaseService.execute(taskId, userId);
    }

    private Task findTask(UUID taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
    }

    private UUID resolveTeamId(Task task) {
        if (task.getSprint() != null) return task.getSprint().getTeam().getId();
        if (task.getBacklog() != null) return task.getBacklog().getTeam().getId();
        return null;
    }
}
