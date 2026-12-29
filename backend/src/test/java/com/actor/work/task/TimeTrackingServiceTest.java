package com.actor.work.task;

import com.actor.identity.user.User;
import com.actor.identity.user.UserRepository;
import com.actor.shared.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Zeiterfassung: Nur der Besitzer eines laufenden Timers darf ihn stoppen, und nur über die Task,
 * zu der der Eintrag gehört.
 */
class TimeTrackingServiceTest {

    private TaskTimeEntryRepository entries;
    private TaskRepository tasks;
    private UserRepository users;
    private TimeTrackingService service;

    private final UUID taskId = UUID.randomUUID();
    private final UUID ownerId = UUID.randomUUID();
    private final UUID fremderId = UUID.randomUUID();
    private final UUID entryId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        entries = mock(TaskTimeEntryRepository.class);
        tasks = mock(TaskRepository.class);
        users = mock(UserRepository.class);
        service = new TimeTrackingService(entries, tasks, users);
    }

    @Test
    void besitzerStopptSeinenTimer() {
        TaskTimeEntry entry = runningEntry(taskId, ownerId);
        when(entries.findById(entryId)).thenReturn(Optional.of(entry));
        when(entries.save(any(TaskTimeEntry.class))).thenAnswer(inv -> inv.getArgument(0));

        TaskTimeEntryDto dto = service.stop(taskId, entryId, ownerId);

        assertThat(entry.getEndAt()).isNotNull();
        assertThat(dto.active()).isFalse();
        assertThat(dto.endAt()).isNotNull();
    }

    @Test
    void fremderNutzerKannFremdenTimerNichtStoppen() {
        TaskTimeEntry entry = runningEntry(taskId, ownerId);
        when(entries.findById(entryId)).thenReturn(Optional.of(entry));

        assertThatThrownBy(() -> service.stop(taskId, entryId, fremderId))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(entry.getEndAt()).isNull();
        verify(entries, never()).save(any());
    }

    @Test
    void eintragUnterFremderTaskIstNichtAuffindbar() {
        TaskTimeEntry entry = runningEntry(UUID.randomUUID(), ownerId);
        when(entries.findById(entryId)).thenReturn(Optional.of(entry));

        assertThatThrownBy(() -> service.stop(taskId, entryId, ownerId))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(entry.getEndAt()).isNull();
    }

    private TaskTimeEntry runningEntry(UUID forTask, UUID forUser) {
        Task task = new Task();
        task.setId(forTask);
        User user = new User();
        user.setId(forUser);
        TaskTimeEntry entry = new TaskTimeEntry();
        entry.setTask(task);
        entry.setUser(user);
        entry.setStartAt(Instant.now().minusSeconds(60));
        return entry;
    }
}
