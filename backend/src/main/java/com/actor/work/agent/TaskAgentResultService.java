package com.actor.work.agent;

import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.work.task.Task;
import com.actor.work.task.TaskRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class TaskAgentResultService {

    private static final Logger log = LoggerFactory.getLogger(TaskAgentResultService.class);

    private final TaskAgentResultRepository repository;
    private final TaskRepository taskRepository;
    private final ObjectMapper objectMapper;

    public TaskAgentResultService(TaskAgentResultRepository repository,
                                   TaskRepository taskRepository,
                                   ObjectMapper objectMapper) {
        this.repository = repository;
        this.taskRepository = taskRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public TaskAgentResult upsertText(UUID taskId, AgentRole role, String textContent) {
        return upsert(taskId, role, AgentResultType.TEXT, textContent, null);
    }

    @Transactional
    public TaskAgentResult upsertWithMetadata(UUID taskId, AgentRole role,
                                               AgentResultType resultType, Object metadataObject) {
        String metadataJson = toJson(metadataObject);
        return upsert(taskId, role, resultType, null, metadataJson);
    }

    @Transactional
    public TaskAgentResult upsert(UUID taskId, AgentRole role, AgentResultType resultType,
                                   String textContent, String metadataJson) {
        return repository.findByTaskIdAndAgentRole(taskId, role)
                .map(existing -> {
                    existing.setResultType(resultType);
                    existing.setTextContent(textContent);
                    existing.setMetadata(metadataJson);
                    existing.setUpdatedAt(Instant.now());
                    return repository.save(existing);
                })
                .orElseGet(() -> {
                    Task task = taskRepository.findById(taskId)
                            .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + taskId));
                    TaskAgentResult result = new TaskAgentResult();
                    result.setTask(task);
                    result.setAgentRole(role);
                    result.setResultType(resultType);
                    result.setTextContent(textContent);
                    result.setMetadata(metadataJson);
                    return repository.save(result);
                });
    }

    @Transactional(readOnly = true)
    public List<TaskAgentResultDto> getAllForTask(UUID taskId) {
        return repository.findAllByTaskId(taskId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public TaskAgentResultDto getForTaskAndRole(UUID taskId, AgentRole role) {
        return repository.findByTaskIdAndAgentRole(taskId, role)
                .map(this::toDto)
                .orElse(null);
    }

    public TaskAgentResultDto toDto(TaskAgentResult result) {
        Object metadata = null;
        if (result.getMetadata() != null) {
            try {
                metadata = objectMapper.readValue(result.getMetadata(), Object.class);
            } catch (Exception e) {
                log.warn("Failed to parse metadata JSON for result {}: {}", result.getId(), e.getMessage());
                metadata = result.getMetadata();
            }
        }
        return new TaskAgentResultDto(
                result.getId(),
                result.getTask().getId(),
                result.getAgentRole(),
                result.getResultType(),
                result.getTextContent(),
                metadata,
                result.getCreatedAt(),
                result.getUpdatedAt()
        );
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> parseMetadata(TaskAgentResult result) {
        if (result.getMetadata() == null) return Map.of();
        try {
            return objectMapper.readValue(result.getMetadata(), Map.class);
        } catch (Exception e) {
            log.warn("Failed to parse metadata for {}: {}", result.getId(), e.getMessage());
            return Map.of();
        }
    }

    public String toJson(Object obj) {
        if (obj == null) return null;
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            log.error("Failed to serialize to JSON", e);
            return "{}";
        }
    }
}
