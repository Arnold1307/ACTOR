package com.actor.work.sprint;

import com.actor.collaboration.document.DocumentDto;
import com.actor.work.backlog.Backlog;
import com.actor.work.backlog.BacklogRepository;
import com.actor.work.sprint.Sprint;
import com.actor.work.task.Task;
import com.actor.work.task.TaskColumn;
import com.actor.team.Team;
import com.actor.work.sprint.SprintStatus;
import com.actor.work.task.TaskDto;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.work.sprint.SprintRepository;
import com.actor.work.task.TaskRepository;
import com.actor.team.TeamRepository;
import com.actor.shared.mapper.DtoMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class SprintService implements SprintContract {

    /** Minimale Sprint-Laufzeit — Spiegelbild der Client-Regel in work/sprintValidation.ts. */
    private static final int MIN_SPRINT_DURATION_DAYS = 3;

    private final SprintRepository sprintRepository;
    private final TeamRepository teamRepository;
    private final TaskRepository taskRepository;
    private final BacklogRepository backlogRepository;
    private final SprintDocumentService sprintDocumentService;
    private final DtoMapper mapper;

    public SprintService(SprintRepository sprintRepository, TeamRepository teamRepository,
                         TaskRepository taskRepository, BacklogRepository backlogRepository,
                         SprintDocumentService sprintDocumentService, DtoMapper mapper) {
        this.sprintRepository = sprintRepository;
        this.teamRepository = teamRepository;
        this.taskRepository = taskRepository;
        this.backlogRepository = backlogRepository;
        this.sprintDocumentService = sprintDocumentService;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<SprintDto> getAll(UUID teamId) {
        return sprintRepository.findByTeamIdOrderByStartDateDesc(teamId).stream()
                .map(mapper::toSprintDto).toList();
    }

    @Override
    @Transactional
    public SprintDto create(UUID teamId, CreateSprintRequest req) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
        validateDates(teamId, req.startDate(), req.endDate());
        Sprint sprint = new Sprint();
        sprint.setTeam(team);
        sprint.setName(req.name());
        sprint.setGoal(req.goal());
        sprint.setStartDate(req.startDate());
        sprint.setEndDate(req.endDate());
        return mapper.toSprintDto(sprintRepository.save(sprint));
    }

    @Transactional(readOnly = true)
    public SprintDto getActive(UUID teamId) {
        Sprint sprint = sprintRepository.findByTeamIdAndStatus(teamId, SprintStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("No active sprint"));
        return mapper.toSprintDto(sprint);
    }

    @Transactional(readOnly = true)
    public SprintDto getById(UUID teamId, UUID sprintId) {
        return mapper.toSprintDto(findSprint(teamId, sprintId));
    }

    @Transactional
    public SprintDto update(UUID teamId, UUID sprintId, UpdateSprintRequest req) {
        Sprint sprint = findSprint(teamId, sprintId);
        LocalDate start = req.startDate() != null ? req.startDate() : sprint.getStartDate();
        LocalDate end = req.endDate() != null ? req.endDate() : sprint.getEndDate();
        validateEditedRange(sprint.getTeam().getId(), sprintId, start, end);
        if (req.name() != null) sprint.setName(req.name());
        if (req.goal() != null) sprint.setGoal(req.goal());
        if (req.startDate() != null) sprint.setStartDate(req.startDate());
        if (req.endDate() != null) sprint.setEndDate(req.endDate());
        return mapper.toSprintDto(sprintRepository.save(sprint));
    }

    @Transactional
    public SprintDto updateStatus(UUID teamId, UUID sprintId, SprintStatusRequest req) {
        Sprint sprint = findSprint(teamId, sprintId);
        requireNotCompleted(sprint);
        if (req.status() == SprintStatus.ACTIVE) {
            sprintRepository.findByTeamIdAndStatus(sprint.getTeam().getId(), SprintStatus.ACTIVE)
                    .ifPresent(active -> { throw new IllegalArgumentException("Team already has an active sprint"); });
        }
        sprint.setStatus(req.status());
        return mapper.toSprintDto(sprintRepository.save(sprint));
    }

    @Transactional
    public TaskDto moveTaskToSprint(UUID teamId, UUID sprintId, UUID taskId) {
        Sprint sprint = findSprint(teamId, sprintId);
        if (sprint.getStatus() == SprintStatus.COMPLETED) {
            throw new IllegalArgumentException("Tasks können nicht in einen abgeschlossenen Sprint verschoben werden");
        }
        Task task = taskRepository.findById(taskId)
                .filter(t -> belongsToTeam(t, teamId))
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        task.setBacklog(null);
        task.setSprint(sprint);
        return mapper.toTaskDto(taskRepository.save(task));
    }

    @Transactional
    public TaskDto moveTaskToBacklog(UUID teamId, UUID sprintId, UUID taskId) {
        findSprint(teamId, sprintId);
        Task task = taskRepository.findById(taskId)
                .filter(t -> belongsToTeam(t, teamId))
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        Backlog backlog = backlogRepository.findByTeamId(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Backlog not found"));
        task.setSprint(null);
        task.setBacklog(backlog);
        return mapper.toTaskDto(taskRepository.save(task));
    }

    @Transactional
    public SprintCompletionResultDto complete(UUID teamId, UUID sprintId, UUID userId) {
        Sprint sprint = findSprint(teamId, sprintId);
        requireNotCompleted(sprint);
        sprint.setStatus(SprintStatus.COMPLETED);
        Sprint saved = sprintRepository.save(sprint);
        DocumentDto retroDocument = sprintDocumentService.generateRetroDocument(saved, userId);
        return new SprintCompletionResultDto(mapper.toSprintDto(saved), retroDocument);
    }

    @Transactional(readOnly = true)
    public SprintPlanningDto getPlanningData(UUID teamId, UUID completedSprintId) {
        Sprint sprint = findSprint(teamId, completedSprintId);
        List<TaskDto> suggestedTasks = sprint.getTasks().stream()
                .filter(t -> t.getColumn() != TaskColumn.DEVOPS && t.getColumn() != TaskColumn.FINISH)
                .map(mapper::toTaskDto)
                .toList();
        Backlog backlog = backlogRepository.findByTeamId(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Backlog not found"));
        List<TaskDto> backlogTasks = taskRepository.findByBacklogId(backlog.getId()).stream()
                .map(mapper::toTaskDto)
                .toList();
        return new SprintPlanningDto(sprint.getId(), sprint.getName(), backlogTasks, suggestedTasks);
    }

    @Transactional
    public void reorderTasks(UUID teamId, UUID sprintId, List<UUID> taskIds) {
        findSprint(teamId, sprintId);
        for (int i = 0; i < taskIds.size(); i++) {
            final int pos = i;
            taskRepository.findById(taskIds.get(i)).filter(t -> belongsToTeam(t, teamId)).ifPresent(task -> {
                task.setPosition(pos);
                taskRepository.save(task);
            });
        }
    }

    @Transactional(readOnly = true)
    public BurndownDto getBurndown(UUID teamId, UUID sprintId) {
        Sprint sprint = findSprint(teamId, sprintId);

        List<Task> tasks = sprint.getTasks();
        int totalPoints = tasks.stream().mapToInt(t -> t.getVelocity() != null ? t.getVelocity() : 1).sum();
        int completedPoints = tasks.stream()
                .filter(t -> t.getColumn() == TaskColumn.FINISH)
                .mapToInt(t -> t.getVelocity() != null ? t.getVelocity() : 1)
                .sum();

        LocalDate start = sprint.getStartDate();
        LocalDate end = sprint.getEndDate();
        LocalDate today = LocalDate.now();
        LocalDate chartEnd = today.isBefore(end) ? today : end;

        // Ideal burndown: linear from totalPoints to 0 over sprint duration
        long sprintDays = start.until(end, java.time.temporal.ChronoUnit.DAYS) + 1;
        List<BurndownDto.BurndownPoint> ideal = new ArrayList<>();
        List<BurndownDto.BurndownPoint> actual = new ArrayList<>();

        for (LocalDate date = start; !date.isAfter(chartEnd); date = date.plusDays(1)) {
            long dayIndex = start.until(date, java.time.temporal.ChronoUnit.DAYS);
            int idealRemaining = (int) Math.round(totalPoints * (1.0 - (double) dayIndex / (sprintDays - 1)));
            ideal.add(new BurndownDto.BurndownPoint(date.toString(), Math.max(0, idealRemaining)));

            // Actual: count points of tasks that were NOT finished by end of this day
            final LocalDate d = date;
            int finishedByDay = tasks.stream()
                    .filter(t -> t.getColumn() == TaskColumn.FINISH
                            && t.getUpdatedAt() != null
                            && !t.getUpdatedAt().atZone(ZoneOffset.UTC).toLocalDate().isAfter(d))
                    .mapToInt(t -> t.getVelocity() != null ? t.getVelocity() : 1)
                    .sum();
            actual.add(new BurndownDto.BurndownPoint(date.toString(), totalPoints - finishedByDay));
        }

        return new BurndownDto(totalPoints, completedPoints, ideal, actual);
    }

    @Transactional
    public SprintDto planNextSprint(UUID teamId, PlanNextSprintRequest req) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
        validateDates(teamId, req.startDate(), req.endDate());
        Sprint sprint = new Sprint();
        sprint.setTeam(team);
        sprint.setName(req.name());
        sprint.setGoal(req.goal());
        sprint.setStartDate(req.startDate());
        sprint.setEndDate(req.endDate());
        Sprint saved = sprintRepository.save(sprint);
        for (UUID taskId : req.taskIds()) {
            taskRepository.findById(taskId).filter(t -> belongsToTeam(t, teamId)).ifPresent(task -> {
                task.setBacklog(null);
                task.setSprint(saved);
                taskRepository.save(task);
            });
        }
        return mapper.toSprintDto(sprintRepository.findById(saved.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Sprint not found")));
    }

    /** Abgeschlossen ist ein Endzustand: kein erneutes Aktivieren, kein zweites Retro-Dokument. */
    private static void requireNotCompleted(Sprint sprint) {
        if (sprint.getStatus() == SprintStatus.COMPLETED) {
            throw new IllegalStateException("Der Sprint ist bereits abgeschlossen");
        }
    }

    /** Ein Sprint eines anderen Teams wird wie ein unbekannter Sprint behandelt. */
    private Sprint findSprint(UUID teamId, UUID sprintId) {
        return sprintRepository.findById(sprintId)
                .filter(s -> s.getTeam().getId().equals(teamId))
                .orElseThrow(() -> new ResourceNotFoundException("Sprint not found"));
    }

    /** Team einer Task über Sprint oder Backlog, wie in TeamSecurity.canAccessTask; ohne Zuordnung: verweigert. */
    private static boolean belongsToTeam(Task task, UUID teamId) {
        Team team = task.getSprint() != null ? task.getSprint().getTeam()
                : task.getBacklog() != null ? task.getBacklog().getTeam() : null;
        return team != null && team.getId().equals(teamId);
    }

    /**
     * Regeln fuer einen neuen Sprint-Zeitraum — identisch zur Client-Vorpruefung in
     * frontend/src/renderer/src/work/sprintValidation.ts, damit UI und API dieselben
     * Grenzen setzen. Beruehrung der Tagesgrenzen zaehlt als Ueberschneidung (ADR-014).
     */
    private void validateDates(UUID teamId, LocalDate start, LocalDate end) {
        if (start.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Startdatum darf nicht in der Vergangenheit liegen");
        }
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("Enddatum muss nach dem Startdatum liegen");
        }
        if (ChronoUnit.DAYS.between(start, end) < MIN_SPRINT_DURATION_DAYS) {
            throw new IllegalArgumentException("Sprint muss mindestens " + MIN_SPRINT_DURATION_DAYS + " Tage dauern");
        }
        if (hasOverlap(teamId, start, end, null)) {
            throw new IllegalArgumentException("in diesem Zeitraum existiert schon ein Sprint");
        }
    }

    /**
     * Regeln fuer die Änderung eines bestehenden Sprints. Bewusst loser als beim Anlegen:
     * Vergangenheit- und Mindestlaufzeit-Regel fehlen hier, weil sonst ein Sprint, der
     * laeuft oder laengst vorbei ist, gar nicht mehr korrigiert werden koennte.
     * Der Sprint selbst wird bei der Ueberschneidungspruefung ausgenommen — jede
     * Verlaengerung ueberschneidet sich sonst mit sich selbst.
     */
    private void validateEditedRange(UUID teamId, UUID sprintId, LocalDate start, LocalDate end) {
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("Enddatum muss nach dem Startdatum liegen");
        }
        if (hasOverlap(teamId, start, end, sprintId)) {
            throw new IllegalArgumentException("in diesem Zeitraum existiert schon ein Sprint");
        }
    }

    private boolean hasOverlap(UUID teamId, LocalDate start, LocalDate end, UUID excludeSprintId) {
        return sprintRepository.findByTeamIdOrderByStartDateDesc(teamId).stream()
                .filter(s -> excludeSprintId == null || !excludeSprintId.equals(s.getId()))
                .filter(s -> s.getStatus() != SprintStatus.COMPLETED)
                .anyMatch(s -> !s.getEndDate().isBefore(start) && !s.getStartDate().isAfter(end));
    }
}
