package com.actor.work.sprint;

import com.actor.work.backlog.Backlog;
import com.actor.work.backlog.BacklogRepository;
import com.actor.work.task.Task;
import com.actor.work.task.TaskColumn;
import com.actor.work.task.TaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Component
public class SprintScheduler {

    private static final Logger log = LoggerFactory.getLogger(SprintScheduler.class);

    private final SprintRepository sprintRepository;
    private final TaskRepository taskRepository;
    private final BacklogRepository backlogRepository;
    private final SprintDocumentService sprintDocumentService;

    public SprintScheduler(SprintRepository sprintRepository, TaskRepository taskRepository,
                           BacklogRepository backlogRepository, SprintDocumentService sprintDocumentService) {
        this.sprintRepository = sprintRepository;
        this.taskRepository = taskRepository;
        this.backlogRepository = backlogRepository;
        this.sprintDocumentService = sprintDocumentService;
    }

    @Scheduled(cron = "0 0 0 * * *")
    @Transactional
    public void runSprintLifecycle() {
        LocalDate today = LocalDate.now();
        activatePlannedSprints(today);
        expireActiveSprints(today);
    }

    private void activatePlannedSprints(LocalDate today) {
        List<Sprint> toActivate = sprintRepository.findByStatusAndStartDateLessThanEqual(SprintStatus.PLANNED, today);
        for (Sprint sprint : toActivate) {
            UUID teamId = sprint.getTeam().getId();
            boolean alreadyActive = sprintRepository.findByTeamIdAndStatus(teamId, SprintStatus.ACTIVE).isPresent();
            if (!alreadyActive) {
                sprint.setStatus(SprintStatus.ACTIVE);
                sprintRepository.save(sprint);
                log.info("Auto-activated sprint '{}' (id={}) for team {}", sprint.getName(), sprint.getId(), teamId);
            }
        }
    }

    private void expireActiveSprints(LocalDate today) {
        List<Sprint> expired = sprintRepository.findByStatusAndEndDateLessThanEqual(SprintStatus.ACTIVE, today);
        for (Sprint sprint : expired) {
            UUID teamId = sprint.getTeam().getId();
            List<Task> unfinished = sprint.getTasks().stream()
                    .filter(t -> t.getColumn() != TaskColumn.FINISH)
                    .toList();

            if (!unfinished.isEmpty()) {
                Sprint nextSprint = sprintRepository
                        .findFirstByTeamIdAndStatusOrderByStartDateAsc(teamId, SprintStatus.PLANNED)
                        .orElse(null);

                if (nextSprint != null) {
                    for (Task task : unfinished) {
                        task.setSprint(nextSprint);
                        task.setBacklog(null);
                        taskRepository.save(task);
                    }
                    log.info("Moved {} unfinished tasks from sprint '{}' to '{}'",
                            unfinished.size(), sprint.getName(), nextSprint.getName());
                } else {
                    Backlog backlog = backlogRepository.findByTeamId(teamId).orElse(null);
                    if (backlog != null) {
                        for (Task task : unfinished) {
                            task.setSprint(null);
                            task.setBacklog(backlog);
                            taskRepository.save(task);
                        }
                        log.info("Moved {} unfinished tasks from sprint '{}' back to backlog",
                                unfinished.size(), sprint.getName());
                    }
                }
            }

            sprint.setStatus(SprintStatus.COMPLETED);
            sprintRepository.save(sprint);
            log.info("Auto-completed expired sprint '{}' (id={})", sprint.getName(), sprint.getId());
            try {
                sprintDocumentService.generateRetroDocument(sprint);
                log.info("Generated retro document for sprint '{}'", sprint.getName());
            } catch (Exception e) {
                log.error("Failed to generate retro document for sprint '{}': {}", sprint.getName(), e.getMessage());
            }
        }
    }
}
