package com.actor.work.sprint;

import com.actor.work.task.TaskDto;
import com.actor.work.sprint.SprintService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teams/{teamId}/sprints")
public class SprintController {

    private final SprintService sprintService;
    private final SprintPlannerService sprintPlannerService;

    public SprintController(SprintService sprintService, SprintPlannerService sprintPlannerService) {
        this.sprintService = sprintService;
        this.sprintPlannerService = sprintPlannerService;
    }

    @GetMapping
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public List<SprintDto> getAll(@PathVariable UUID teamId) {
        return sprintService.getAll(teamId);
    }

    @PostMapping
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public SprintDto create(@PathVariable UUID teamId, @Valid @RequestBody CreateSprintRequest req) {
        return sprintService.create(teamId, req);
    }

    @GetMapping("/active")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public SprintDto getActive(@PathVariable UUID teamId) {
        return sprintService.getActive(teamId);
    }

    @GetMapping("/{sprintId}")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public SprintDto getById(@PathVariable UUID teamId, @PathVariable UUID sprintId) {
        return sprintService.getById(teamId, sprintId);
    }

    @PutMapping("/{sprintId}")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public SprintDto update(@PathVariable UUID teamId, @PathVariable UUID sprintId,
                            @Valid @RequestBody UpdateSprintRequest req) {
        return sprintService.update(teamId, sprintId, req);
    }

    @PatchMapping("/{sprintId}/status")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public SprintDto updateStatus(@PathVariable UUID teamId, @PathVariable UUID sprintId,
                                  @Valid @RequestBody SprintStatusRequest req) {
        return sprintService.updateStatus(teamId, sprintId, req);
    }

    @PostMapping("/{sprintId}/tasks/{taskId}")
    @ResponseStatus(HttpStatus.OK)
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public TaskDto moveTaskToSprint(@PathVariable UUID teamId,
                                    @PathVariable UUID sprintId,
                                    @PathVariable UUID taskId) {
        return sprintService.moveTaskToSprint(teamId, sprintId, taskId);
    }

    @PatchMapping("/{sprintId}/tasks/reorder")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public void reorderTasks(@PathVariable UUID teamId,
                             @PathVariable UUID sprintId,
                             @Valid @RequestBody ReorderTasksRequest req) {
        sprintService.reorderTasks(teamId, sprintId, req.taskIds());
    }

    @DeleteMapping("/{sprintId}/tasks/{taskId}")
    @ResponseStatus(HttpStatus.OK)
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public TaskDto moveTaskToBacklog(@PathVariable UUID teamId,
                                     @PathVariable UUID sprintId,
                                     @PathVariable UUID taskId) {
        return sprintService.moveTaskToBacklog(teamId, sprintId, taskId);
    }

    @PostMapping("/{sprintId}/complete")
    @PreAuthorize("@teamSecurity.isScrumMasterOrAdmin(#teamId, authentication)")
    public SprintCompletionResultDto complete(@PathVariable UUID teamId,
                                              @PathVariable UUID sprintId,
                                              Authentication auth) {
        return sprintService.complete(teamId, sprintId, (UUID) auth.getPrincipal());
    }

    @GetMapping("/{sprintId}/burndown")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public BurndownDto getBurndown(@PathVariable UUID teamId, @PathVariable UUID sprintId) {
        return sprintService.getBurndown(teamId, sprintId);
    }

    @GetMapping("/{sprintId}/planning")
    @PreAuthorize("@teamSecurity.isScrumMasterOrAdmin(#teamId, authentication)")
    public SprintPlanningDto getPlanningData(@PathVariable UUID teamId,
                                             @PathVariable UUID sprintId) {
        return sprintService.getPlanningData(teamId, sprintId);
    }

    @PostMapping("/plan")
    @PreAuthorize("@teamSecurity.isScrumMasterOrAdmin(#teamId, authentication)")
    public SprintDto planNextSprint(@PathVariable UUID teamId,
                                    @Valid @RequestBody PlanNextSprintRequest req) {
        return sprintService.planNextSprint(teamId, req);
    }

    @PostMapping("/ai-suggestion")
    @PreAuthorize("@teamSecurity.isScrumMasterOrAdmin(#teamId, authentication)")
    public SprintPlanSuggestionDto getAiPlanSuggestion(@PathVariable UUID teamId,
                                                         @Valid @RequestBody SprintPlannerRequest req,
                                                         Authentication auth) {
        return sprintPlannerService.suggest(teamId, req, (UUID) auth.getPrincipal());
    }
}
