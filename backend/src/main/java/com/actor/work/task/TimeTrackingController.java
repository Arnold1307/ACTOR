package com.actor.work.task;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tasks/{taskId}/time")
@PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
public class TimeTrackingController {

    private final TimeTrackingService service;

    public TimeTrackingController(TimeTrackingService service) {
        this.service = service;
    }

    @PostMapping("/start")
    public TaskTimeEntryDto start(@PathVariable UUID taskId, Authentication auth) {
        return service.start(taskId, (UUID) auth.getPrincipal());
    }

    @PostMapping("/{entryId}/stop")
    public TaskTimeEntryDto stop(@PathVariable UUID taskId,
                                  @PathVariable UUID entryId,
                                  Authentication auth) {
        return service.stop(taskId, entryId, (UUID) auth.getPrincipal());
    }

    @GetMapping
    public List<TaskTimeEntryDto> getEntries(@PathVariable UUID taskId) {
        return service.getEntriesForTask(taskId);
    }

    @GetMapping("/active")
    public ResponseEntity<TaskTimeEntryDto> getActive(@PathVariable UUID taskId, Authentication auth) {
        TaskTimeEntryDto active = service.getActiveEntry(taskId, (UUID) auth.getPrincipal());
        return active != null ? ResponseEntity.ok(active) : ResponseEntity.notFound().build();
    }

    @GetMapping("/total")
    public long getTotal(@PathVariable UUID taskId) {
        return service.getTotalSeconds(taskId);
    }
}
