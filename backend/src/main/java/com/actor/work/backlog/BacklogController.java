package com.actor.work.backlog;

import com.actor.work.task.TaskDto;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teams/{teamId}/backlog")
public class BacklogController {

    private final BacklogService backlogService;
    private final JiraImportService jiraImportService;

    public BacklogController(BacklogService backlogService, JiraImportService jiraImportService) {
        this.backlogService = backlogService;
        this.jiraImportService = jiraImportService;
    }

    @GetMapping
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public List<TaskDto> getTasks(@PathVariable UUID teamId) {
        return backlogService.getTasks(teamId);
    }

    @PostMapping("/tasks")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public TaskDto createTask(@PathVariable UUID teamId,
                              @Valid @RequestBody CreateBacklogTaskRequest req,
                              Authentication authentication) {
        UUID creatorId = UUID.fromString(authentication.getName());
        return backlogService.createTask(teamId, req, creatorId);
    }

    @PostMapping("/import/jira")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public ResponseEntity<JiraImportResult> importFromJira(@PathVariable UUID teamId,
                                                            @Valid @RequestBody JiraImportRequest req) {
        return ResponseEntity.ok(jiraImportService.importIssues(teamId, req));
    }
}
