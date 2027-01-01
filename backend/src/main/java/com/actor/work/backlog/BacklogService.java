package com.actor.work.backlog;

import com.actor.collaboration.document.Document;
import com.actor.collaboration.document.DocumentRepository;
import com.actor.identity.user.User;
import com.actor.identity.user.UserRepository;
import com.actor.work.task.Task;
import com.actor.work.task.TaskColumn;
import com.actor.work.task.TaskDto;
import com.actor.work.task.TaskPriority;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.work.task.TaskRepository;
import com.actor.shared.mapper.DtoMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class BacklogService {

    private final BacklogRepository backlogRepository;
    private final TaskRepository taskRepository;
    private final DocumentRepository documentRepository;
    private final UserRepository userRepository;
    private final DtoMapper mapper;

    public BacklogService(BacklogRepository backlogRepository, TaskRepository taskRepository,
                          DocumentRepository documentRepository, UserRepository userRepository,
                          DtoMapper mapper) {
        this.backlogRepository = backlogRepository;
        this.taskRepository = taskRepository;
        this.documentRepository = documentRepository;
        this.userRepository = userRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<TaskDto> getTasks(UUID teamId) {
        Backlog backlog = backlogRepository.findByTeamId(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Backlog not found"));
        return taskRepository.findByBacklogId(backlog.getId()).stream()
                .map(mapper::toTaskDto).toList();
    }

    @Transactional
    public TaskDto createTask(UUID teamId, CreateBacklogTaskRequest req, UUID creatorId) {
        Backlog backlog = backlogRepository.findByTeamId(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Backlog not found"));
        com.actor.work.task.DesignGate.requireNoDirectCoderEntry(req.column());
        Task task = new Task();
        String desc = req.description().trim();
        String title = (req.title() != null && !req.title().isBlank())
                ? req.title().trim()
                : (desc.length() > 60 ? desc.substring(0, 57) + "..." : desc);
        task.setTitle(title);
        task.setDescription(desc);
        task.setPriority(req.priority() != null ? req.priority() : TaskPriority.MEDIUM);
        task.setColumn(req.column() != null ? req.column() : TaskColumn.REQUIREMENT_ENGINEER);
        task.setVelocity(req.velocity());
        task.setBacklog(backlog);
        if (req.documentId() != null) {
            Document doc = documentRepository.findById(req.documentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Document not found"));
            task.setDocument(doc);
        }
        Task saved = taskRepository.save(task);
        // Auto-add creator as watcher so they are notified about tasks they create in other teams
        userRepository.findById(creatorId).ifPresent(creator -> {
            saved.getWatchers().add(creator);
            taskRepository.save(saved);
        });
        return mapper.toTaskDto(saved);
    }
}
