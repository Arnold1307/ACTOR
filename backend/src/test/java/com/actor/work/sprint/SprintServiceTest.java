package com.actor.work.sprint;

import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.mapper.DtoMapper;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import com.actor.work.backlog.BacklogRepository;
import com.actor.work.backlog.Backlog;
import com.actor.work.task.Task;
import com.actor.work.task.TaskColumn;
import com.actor.work.task.TaskDto;
import com.actor.work.task.TaskPriority;
import com.actor.work.task.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SprintServiceTest {

    @Mock SprintRepository sprintRepository;
    @Mock TeamRepository teamRepository;
    @Mock TaskRepository taskRepository;
    @Mock BacklogRepository backlogRepository;
    @Mock SprintDocumentService sprintDocumentService;
    @Mock DtoMapper mapper;

    SprintService sprintService;

    UUID teamId = UUID.randomUUID();
    UUID sprintId = UUID.randomUUID();
    Team team;

    @BeforeEach
    void setUp() {
        sprintService = new SprintService(
                sprintRepository, teamRepository, taskRepository,
                backlogRepository, sprintDocumentService, mapper);

        team = new Team();
        team.setId(teamId);
        team.setName("Test Team");
    }

    // ── create ────────────────────────────────────────────────────────────────

    @Test
    void create_succeedsForNonOverlappingSprints() {
        // Arrange
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));
        when(sprintRepository.findByTeamIdOrderByStartDateDesc(teamId)).thenReturn(List.of());

        Sprint savedSprint = buildSprint(sprintId, team, LocalDate.now(), LocalDate.now().plusDays(14));
        when(sprintRepository.save(any(Sprint.class))).thenReturn(savedSprint);

        SprintDto expectedDto = buildSprintDto(sprintId, teamId, "Sprint 1", SprintStatus.PLANNED);
        when(mapper.toSprintDto(savedSprint)).thenReturn(expectedDto);

        CreateSprintRequest req = new CreateSprintRequest(
                "Sprint 1", "Deliver feature X",
                LocalDate.now(), LocalDate.now().plusDays(14));

        // Act
        SprintDto result = sprintService.create(teamId, req);

        // Assert
        assertThat(result.name()).isEqualTo("Sprint 1");
        assertThat(result.status()).isEqualTo(SprintStatus.PLANNED);
        verify(sprintRepository).save(any(Sprint.class));
    }

    @Test
    void create_throwsWhenSprintDatesOverlapExistingActiveSprint() {
        // Arrange
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));

        Sprint activeSprint = buildSprint(UUID.randomUUID(), team,
                LocalDate.now().minusDays(3), LocalDate.now().plusDays(11));
        activeSprint.setStatus(SprintStatus.ACTIVE);
        when(sprintRepository.findByTeamIdOrderByStartDateDesc(teamId)).thenReturn(List.of(activeSprint));

        // Overlapping request — starts within the active sprint
        CreateSprintRequest req = new CreateSprintRequest(
                "Overlap Sprint", null,
                LocalDate.now(), LocalDate.now().plusDays(14));

        // Act & Assert
        assertThatThrownBy(() -> sprintService.create(teamId, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("in diesem Zeitraum existiert schon ein Sprint");
    }

    @Test
    void create_doesNotThrowWhenOverlapIsWithCompletedSprint() {
        // Arrange
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));

        Sprint completedSprint = buildSprint(UUID.randomUUID(), team,
                LocalDate.now().minusDays(3), LocalDate.now().plusDays(11));
        completedSprint.setStatus(SprintStatus.COMPLETED);
        when(sprintRepository.findByTeamIdOrderByStartDateDesc(teamId)).thenReturn(List.of(completedSprint));

        Sprint savedSprint = buildSprint(sprintId, team, LocalDate.now(), LocalDate.now().plusDays(14));
        when(sprintRepository.save(any(Sprint.class))).thenReturn(savedSprint);

        SprintDto expectedDto = buildSprintDto(sprintId, teamId, "New Sprint", SprintStatus.PLANNED);
        when(mapper.toSprintDto(savedSprint)).thenReturn(expectedDto);

        CreateSprintRequest req = new CreateSprintRequest(
                "New Sprint", null,
                LocalDate.now(), LocalDate.now().plusDays(14));

        // Act — should not throw because the overlapping sprint is COMPLETED
        SprintDto result = sprintService.create(teamId, req);

        // Assert
        assertThat(result).isNotNull();
        verify(sprintRepository).save(any(Sprint.class));
    }

    @Test
    void create_throwsWhenStartDateIsInThePast() {
        // Arrange
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));

        CreateSprintRequest req = new CreateSprintRequest(
                "Past Sprint", null,
                LocalDate.now().minusDays(1), LocalDate.now().plusDays(13));

        // Act & Assert
        assertThatThrownBy(() -> sprintService.create(teamId, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Vergangenheit");
    }

    @Test
    void create_throwsWhenEndDateIsNotAfterStartDate() {
        // Arrange
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));

        CreateSprintRequest req = new CreateSprintRequest(
                "Wrong Range Sprint", null,
                LocalDate.now().plusDays(7), LocalDate.now().plusDays(7));

        // Act & Assert
        assertThatThrownBy(() -> sprintService.create(teamId, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Enddatum");
    }

    @Test
    void create_throwsWhenSprintIsShorterThanThreeDays() {
        // Arrange
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));

        CreateSprintRequest req = new CreateSprintRequest(
                "Too Short Sprint", null,
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(3));

        // Act & Assert
        assertThatThrownBy(() -> sprintService.create(teamId, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("mindestens 3 Tage");
    }

    @Test
    void create_throwsResourceNotFoundWhenTeamDoesNotExist() {
        // Arrange
        when(teamRepository.findById(teamId)).thenReturn(Optional.empty());

        CreateSprintRequest req = new CreateSprintRequest(
                "No Team Sprint", null,
                LocalDate.now(), LocalDate.now().plusDays(7));

        // Act & Assert
        assertThatThrownBy(() -> sprintService.create(teamId, req))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ── getActive ─────────────────────────────────────────────────────────────

    @Test
    void getActive_throwsResourceNotFoundWhenNoActiveSprint() {
        // Arrange
        when(sprintRepository.findByTeamIdAndStatus(teamId, SprintStatus.ACTIVE))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> sprintService.getActive(teamId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("No active sprint");
    }

    @Test
    void getActive_returnsActiveSprint() {
        // Arrange
        Sprint activeSprint = buildSprint(sprintId, team, LocalDate.now(), LocalDate.now().plusDays(14));
        activeSprint.setStatus(SprintStatus.ACTIVE);
        when(sprintRepository.findByTeamIdAndStatus(teamId, SprintStatus.ACTIVE))
                .thenReturn(Optional.of(activeSprint));

        SprintDto expectedDto = buildSprintDto(sprintId, teamId, "Active Sprint", SprintStatus.ACTIVE);
        when(mapper.toSprintDto(activeSprint)).thenReturn(expectedDto);

        // Act
        SprintDto result = sprintService.getActive(teamId);

        // Assert
        assertThat(result.status()).isEqualTo(SprintStatus.ACTIVE);
        assertThat(result.id()).isEqualTo(sprintId);
    }

    // ── getById ───────────────────────────────────────────────────────────────

    @Test
    void getById_throwsResourceNotFoundForUnknownId() {
        // Arrange
        when(sprintRepository.findById(sprintId)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> sprintService.getById(teamId, sprintId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Sprint not found");
    }

    @Test
    void getById_returnsDtoForExistingSprint() {
        // Arrange
        Sprint sprint = buildSprint(sprintId, team, LocalDate.now(), LocalDate.now().plusDays(7));
        when(sprintRepository.findById(sprintId)).thenReturn(Optional.of(sprint));

        SprintDto expectedDto = buildSprintDto(sprintId, teamId, "Found Sprint", SprintStatus.PLANNED);
        when(mapper.toSprintDto(sprint)).thenReturn(expectedDto);

        // Act
        SprintDto result = sprintService.getById(teamId, sprintId);

        // Assert
        assertThat(result.id()).isEqualTo(sprintId);
        assertThat(result.name()).isEqualTo("Found Sprint");
    }

    // ── create: adjacent sprint succeeds ─────────────────────────────────────

    @Test
    void create_succeedsForAdjacentSprint() {
        // Arrange — existing sprint ends on day 14, new sprint starts on day 14 (adjacent, no overlap)
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));

        Sprint existingSprint = buildSprint(UUID.randomUUID(), team,
                LocalDate.now(), LocalDate.now().plusDays(13));
        existingSprint.setStatus(SprintStatus.ACTIVE);
        when(sprintRepository.findByTeamIdOrderByStartDateDesc(teamId)).thenReturn(List.of(existingSprint));

        Sprint savedSprint = buildSprint(sprintId, team, LocalDate.now().plusDays(14), LocalDate.now().plusDays(27));
        when(sprintRepository.save(any(Sprint.class))).thenReturn(savedSprint);

        SprintDto expectedDto = buildSprintDto(sprintId, teamId, "Adjacent Sprint", SprintStatus.PLANNED);
        when(mapper.toSprintDto(savedSprint)).thenReturn(expectedDto);

        CreateSprintRequest req = new CreateSprintRequest(
                "Adjacent Sprint", null,
                LocalDate.now().plusDays(14), LocalDate.now().plusDays(27));

        // Act
        SprintDto result = sprintService.create(teamId, req);

        // Assert
        assertThat(result).isNotNull();
        verify(sprintRepository).save(any(Sprint.class));
    }

    // ── moveTaskToSprint ─────────────────────────────────────────────────────

    @Test
    void moveTaskToSprint_throwsWhenSprintIsCompleted() {
        // Arrange
        Sprint completedSprint = buildSprint(sprintId, team, LocalDate.now().minusDays(14), LocalDate.now().minusDays(1));
        completedSprint.setStatus(SprintStatus.COMPLETED);
        when(sprintRepository.findById(sprintId)).thenReturn(Optional.of(completedSprint));

        UUID taskId = UUID.randomUUID();

        // Act & Assert
        assertThatThrownBy(() -> sprintService.moveTaskToSprint(teamId, sprintId, taskId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Tasks können nicht in einen abgeschlossenen Sprint verschoben werden");
    }

    @Test
    void moveTaskToSprint_succeedsWhenSprintIsActive() {
        // Arrange
        Sprint activeSprint = buildSprint(sprintId, team, LocalDate.now(), LocalDate.now().plusDays(13));
        activeSprint.setStatus(SprintStatus.ACTIVE);
        when(sprintRepository.findById(sprintId)).thenReturn(Optional.of(activeSprint));

        UUID taskId = UUID.randomUUID();
        Backlog teamBacklog = new Backlog();
        teamBacklog.setTeam(team);
        Task task = new Task();
        task.setId(taskId);
        task.setTitle("Test Task");
        task.setColumn(TaskColumn.REQUIREMENT_ENGINEER);
        task.setBacklog(teamBacklog);
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));

        Task savedTask = new Task();
        savedTask.setId(taskId);
        savedTask.setTitle("Test Task");
        savedTask.setSprint(activeSprint);
        when(taskRepository.save(any(Task.class))).thenReturn(savedTask);

        TaskDto expectedDto = new TaskDto(taskId, "Test Task", null, TaskPriority.MEDIUM,
                TaskColumn.REQUIREMENT_ENGINEER, sprintId, null, null, null, null,
                List.of(), null, null, null, null, List.of(), null, null);
        when(mapper.toTaskDto(any(Task.class))).thenReturn(expectedDto);

        // Act
        TaskDto result = sprintService.moveTaskToSprint(teamId, sprintId, taskId);

        // Assert
        assertThat(result).isNotNull();
        verify(taskRepository).save(any(Task.class));
    }

    // ── updateStatus ──────────────────────────────────────────────────────────

    @Test
    void updateStatus_throwsWhenTeamAlreadyHasActiveSprint() {
        // Arrange
        Sprint sprint = buildSprint(sprintId, team, LocalDate.now(), LocalDate.now().plusDays(13));
        sprint.setStatus(SprintStatus.PLANNED);
        when(sprintRepository.findById(sprintId)).thenReturn(Optional.of(sprint));

        Sprint existingActive = buildSprint(UUID.randomUUID(), team, LocalDate.now().minusDays(14), LocalDate.now().minusDays(1));
        existingActive.setStatus(SprintStatus.ACTIVE);
        when(sprintRepository.findByTeamIdAndStatus(teamId, SprintStatus.ACTIVE))
                .thenReturn(Optional.of(existingActive));

        SprintStatusRequest req = new SprintStatusRequest(SprintStatus.ACTIVE);

        // Act & Assert
        assertThatThrownBy(() -> sprintService.updateStatus(teamId, sprintId, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Team already has an active sprint");
    }

    @Test
    void completedSprintCannotBeReactivatedOrCompletedAgain() {
        Sprint sprint = buildSprint(sprintId, team, LocalDate.now().minusDays(14), LocalDate.now().minusDays(1));
        sprint.setStatus(SprintStatus.COMPLETED);
        when(sprintRepository.findById(sprintId)).thenReturn(Optional.of(sprint));

        assertThatThrownBy(() -> sprintService.updateStatus(teamId, sprintId, new SprintStatusRequest(SprintStatus.ACTIVE)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> sprintService.complete(teamId, sprintId, UUID.randomUUID()))
                .isInstanceOf(IllegalStateException.class);

        assertThat(sprint.getStatus()).isEqualTo(SprintStatus.COMPLETED);
        verify(sprintRepository, never()).save(any(Sprint.class));
    }

    // ── update ────────────────────────────────────────────────────────────────

    @Test
    void update_throwsWhenEndDateIsNotAfterStartDate() {
        // Arrange
        Sprint sprint = buildSprint(sprintId, team, LocalDate.now(), LocalDate.now().plusDays(13));
        sprint.setStatus(SprintStatus.ACTIVE);
        when(sprintRepository.findById(sprintId)).thenReturn(Optional.of(sprint));

        UpdateSprintRequest req = new UpdateSprintRequest(null, null, null, LocalDate.now());

        // Act & Assert
        assertThatThrownBy(() -> sprintService.update(teamId, sprintId, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Enddatum");
        verify(sprintRepository, never()).save(any(Sprint.class));
    }

    @Test
    void update_allowsStartDateInThePastForRunningSprint() {
        // Arrange — laufender Sprint, dessen Start laengere Zeit zurueckliegt
        Sprint sprint = buildSprint(sprintId, team, LocalDate.now().minusDays(5), LocalDate.now().plusDays(9));
        sprint.setStatus(SprintStatus.ACTIVE);
        when(sprintRepository.findById(sprintId)).thenReturn(Optional.of(sprint));
        when(sprintRepository.findByTeamIdOrderByStartDateDesc(teamId)).thenReturn(List.of());
        when(sprintRepository.save(any(Sprint.class))).thenAnswer(inv -> inv.getArgument(0));
        when(mapper.toSprintDto(sprint)).thenReturn(buildSprintDto(sprintId, teamId, "Sprint 1", SprintStatus.ACTIVE));

        UpdateSprintRequest req = new UpdateSprintRequest(null, null, null, LocalDate.now().plusDays(12));

        // Act
        SprintDto result = sprintService.update(teamId, sprintId, req);

        // Assert
        assertThat(result).isNotNull();
        assertThat(sprint.getEndDate()).isEqualTo(LocalDate.now().plusDays(12));
    }

    @Test
    void update_ignoresTheSprintItselfWhenCheckingOverlap() {
        // Arrange — die Team-Sprintliste enthaelt den bearbeiteten Sprint selbst
        Sprint sprint = buildSprint(sprintId, team, LocalDate.now(), LocalDate.now().plusDays(13));
        sprint.setStatus(SprintStatus.ACTIVE);
        when(sprintRepository.findById(sprintId)).thenReturn(Optional.of(sprint));
        when(sprintRepository.findByTeamIdOrderByStartDateDesc(teamId)).thenReturn(List.of(sprint));
        when(sprintRepository.save(any(Sprint.class))).thenAnswer(inv -> inv.getArgument(0));
        when(mapper.toSprintDto(sprint)).thenReturn(buildSprintDto(sprintId, teamId, "Sprint 1", SprintStatus.ACTIVE));

        UpdateSprintRequest req = new UpdateSprintRequest(null, null, null, LocalDate.now().plusDays(20));

        // Act
        SprintDto result = sprintService.update(teamId, sprintId, req);

        // Assert — Verlaengern ueberschneidet sich nur mit sich selbst
        assertThat(result).isNotNull();
    }

    @Test
    void update_throwsWhenExtendedRangeOverlapsAnotherActiveSprint() {
        // Arrange
        Sprint sprint = buildSprint(sprintId, team, LocalDate.now(), LocalDate.now().plusDays(13));
        sprint.setStatus(SprintStatus.ACTIVE);
        Sprint other = buildSprint(UUID.randomUUID(), team, LocalDate.now().plusDays(10), LocalDate.now().plusDays(24));
        other.setStatus(SprintStatus.ACTIVE);

        when(sprintRepository.findById(sprintId)).thenReturn(Optional.of(sprint));
        when(sprintRepository.findByTeamIdOrderByStartDateDesc(teamId)).thenReturn(List.of(sprint, other));

        UpdateSprintRequest req = new UpdateSprintRequest(null, null, null, LocalDate.now().plusDays(15));

        // Act & Assert
        assertThatThrownBy(() -> sprintService.update(teamId, sprintId, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("in diesem Zeitraum existiert schon ein Sprint");
        verify(sprintRepository, never()).save(any(Sprint.class));
    }

    @Test
    void update_ignoresCompletedSprintsWhenCheckingOverlap() {
        // Arrange
        Sprint sprint = buildSprint(sprintId, team, LocalDate.now(), LocalDate.now().plusDays(13));
        sprint.setStatus(SprintStatus.ACTIVE);
        Sprint completed = buildSprint(UUID.randomUUID(), team, LocalDate.now().plusDays(10), LocalDate.now().plusDays(24));
        completed.setStatus(SprintStatus.COMPLETED);

        when(sprintRepository.findById(sprintId)).thenReturn(Optional.of(sprint));
        when(sprintRepository.findByTeamIdOrderByStartDateDesc(teamId)).thenReturn(List.of(sprint, completed));
        when(sprintRepository.save(any(Sprint.class))).thenAnswer(inv -> inv.getArgument(0));
        when(mapper.toSprintDto(sprint)).thenReturn(buildSprintDto(sprintId, teamId, "Sprint 1", SprintStatus.ACTIVE));

        UpdateSprintRequest req = new UpdateSprintRequest(null, null, null, LocalDate.now().plusDays(15));

        // Act
        SprintDto result = sprintService.update(teamId, sprintId, req);

        // Assert
        assertThat(result).isNotNull();
    }

    // ── planNextSprint ────────────────────────────────────────────────────────

    @Test
    void planNextSprint_succeedsWithValidDatesAndNoOverlap() {
        // Arrange
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));
        when(sprintRepository.findByTeamIdOrderByStartDateDesc(teamId)).thenReturn(List.of());

        Sprint savedSprint = buildSprint(sprintId, team, LocalDate.now().plusDays(1), LocalDate.now().plusDays(15));
        when(sprintRepository.save(any(Sprint.class))).thenReturn(savedSprint);
        when(sprintRepository.findById(sprintId)).thenReturn(Optional.of(savedSprint));
        when(mapper.toSprintDto(savedSprint)).thenReturn(buildSprintDto(sprintId, teamId, "Sprint 5", SprintStatus.PLANNED));

        PlanNextSprintRequest req = new PlanNextSprintRequest(
                "Sprint 5", "Deliver feature Y",
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(15), List.of());

        // Act
        SprintDto result = sprintService.planNextSprint(teamId, req);

        // Assert
        assertThat(result.name()).isEqualTo("Sprint 5");
        verify(sprintRepository).save(any(Sprint.class));
    }

    @Test
    void planNextSprint_throwsWhenSprintDatesOverlapExistingActiveSprint() {
        // Arrange
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));

        Sprint activeSprint = buildSprint(UUID.randomUUID(), team,
                LocalDate.now().minusDays(3), LocalDate.now().plusDays(11));
        activeSprint.setStatus(SprintStatus.ACTIVE);
        when(sprintRepository.findByTeamIdOrderByStartDateDesc(teamId)).thenReturn(List.of(activeSprint));

        PlanNextSprintRequest req = new PlanNextSprintRequest(
                "Sprint 5", null,
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(15), List.of());

        // Act & Assert
        assertThatThrownBy(() -> sprintService.planNextSprint(teamId, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("in diesem Zeitraum existiert schon ein Sprint");
        verify(sprintRepository, never()).save(any(Sprint.class));
    }

    @Test
    void planNextSprint_doesNotThrowWhenOverlapIsWithCompletedSprint() {
        // Arrange
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));

        Sprint completedSprint = buildSprint(UUID.randomUUID(), team,
                LocalDate.now().minusDays(14), LocalDate.now());
        completedSprint.setStatus(SprintStatus.COMPLETED);
        when(sprintRepository.findByTeamIdOrderByStartDateDesc(teamId)).thenReturn(List.of(completedSprint));

        Sprint savedSprint = buildSprint(sprintId, team, LocalDate.now().plusDays(1), LocalDate.now().plusDays(15));
        when(sprintRepository.save(any(Sprint.class))).thenReturn(savedSprint);
        when(sprintRepository.findById(sprintId)).thenReturn(Optional.of(savedSprint));
        when(mapper.toSprintDto(savedSprint)).thenReturn(buildSprintDto(sprintId, teamId, "Sprint 5", SprintStatus.PLANNED));

        PlanNextSprintRequest req = new PlanNextSprintRequest(
                "Sprint 5", null,
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(15), List.of());

        // Act
        SprintDto result = sprintService.planNextSprint(teamId, req);

        // Assert
        assertThat(result).isNotNull();
    }

    @Test
    void planNextSprint_throwsWhenStartDateIsInThePast() {
        // Arrange
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));

        PlanNextSprintRequest req = new PlanNextSprintRequest(
                "Sprint 5", null,
                LocalDate.now().minusDays(2), LocalDate.now().plusDays(12), List.of());

        // Act & Assert
        assertThatThrownBy(() -> sprintService.planNextSprint(teamId, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Vergangenheit");
    }

    @Test
    void planNextSprint_throwsWhenSprintIsShorterThanThreeDays() {
        // Arrange
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));

        PlanNextSprintRequest req = new PlanNextSprintRequest(
                "Sprint 5", null,
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(2), List.of());

        // Act & Assert
        assertThatThrownBy(() -> sprintService.planNextSprint(teamId, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("mindestens 3 Tage");
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private Sprint buildSprint(UUID id, Team team, LocalDate start, LocalDate end) {
        Sprint sprint = new Sprint();
        sprint.setId(id);
        sprint.setTeam(team);
        sprint.setName("Sprint");
        sprint.setStartDate(start);
        sprint.setEndDate(end);
        sprint.setStatus(SprintStatus.PLANNED);
        return sprint;
    }

    private SprintDto buildSprintDto(UUID id, UUID teamId, String name, SprintStatus status) {
        return new SprintDto(id, teamId, name, null,
                LocalDate.now(), LocalDate.now().plusDays(14),
                status, List.of());
    }
}
