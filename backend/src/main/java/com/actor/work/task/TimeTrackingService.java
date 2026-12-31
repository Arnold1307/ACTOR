package com.actor.work.task;

import com.actor.identity.user.User;
import com.actor.identity.user.UserRepository;
import com.actor.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class TimeTrackingService implements TimeTrackingContract {

    private final TaskTimeEntryRepository entryRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;

    public TimeTrackingService(TaskTimeEntryRepository entryRepository,
                                TaskRepository taskRepository,
                                UserRepository userRepository) {
        this.entryRepository = entryRepository;
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public TaskTimeEntryDto start(UUID taskId, UUID userId) {
        // Stop any existing open entry for this user + task
        entryRepository.findByTaskIdAndUserIdAndEndAtIsNull(taskId, userId)
                .ifPresent(e -> { e.setEndAt(Instant.now()); entryRepository.save(e); });

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        TaskTimeEntry entry = new TaskTimeEntry();
        entry.setTask(task);
        entry.setUser(user);
        entry.setStartAt(Instant.now());
        return toDto(entryRepository.save(entry));
    }

    @Override
    @Transactional
    public TaskTimeEntryDto stop(UUID taskId, UUID entryId, UUID userId) {
        TaskTimeEntry entry = entryRepository.findById(entryId)
                .filter(e -> e.getTask() != null && taskId.equals(e.getTask().getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Time entry not found"));
        if (entry.getUser() == null || !userId.equals(entry.getUser().getId())) {
            throw new AccessDeniedException("Nur der Besitzer kann den Timer stoppen");
        }
        if (entry.getEndAt() != null) {
            throw new IllegalStateException("Timer already stopped");
        }
        entry.setEndAt(Instant.now());
        return toDto(entryRepository.save(entry));
    }

    @Transactional(readOnly = true)
    public List<TaskTimeEntryDto> getEntriesForTask(UUID taskId) {
        return entryRepository.findByTaskIdOrderByStartAtDesc(taskId).stream()
                .map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public TaskTimeEntryDto getActiveEntry(UUID taskId, UUID userId) {
        return entryRepository.findByTaskIdAndUserIdAndEndAtIsNull(taskId, userId)
                .map(this::toDto).orElse(null);
    }

    @Transactional(readOnly = true)
    public long getTotalSeconds(UUID taskId) {
        return entryRepository.sumSecondsForTask(taskId);
    }

    private TaskTimeEntryDto toDto(TaskTimeEntry e) {
        long duration = e.getEndAt() != null ? e.durationSeconds()
                : Instant.now().getEpochSecond() - e.getStartAt().getEpochSecond();
        return new TaskTimeEntryDto(
                e.getId(),
                e.getTask().getId(),
                e.getUser().getId(),
                e.getUser().getUsername(),
                e.getStartAt(),
                e.getEndAt(),
                duration,
                e.getEndAt() == null
        );
    }
}
