package com.actor.work.task;

import com.actor.work.agent.AgentMessageService;
import com.actor.work.agent.KnowledgeBaseResultDto;
import com.actor.work.agent.PipelineService;
import com.actor.work.task.TaskService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tasks")
public class TaskController {

    private final TaskService taskService;
    private final AgentMessageService agentMessageService;
    private final TitleGenerationService titleGenerationService;
    private final PipelineService pipelineService;

    public TaskController(TaskService taskService, AgentMessageService agentMessageService,
                          TitleGenerationService titleGenerationService,
                          PipelineService pipelineService) {
        this.taskService = taskService;
        this.agentMessageService = agentMessageService;
        this.titleGenerationService = titleGenerationService;
        this.pipelineService = pipelineService;
    }

    @PreAuthorize("#req == null or #req.sprintId() == null or @teamSecurity.canAccessSprint(#req.sprintId(), authentication)")
    @PostMapping
    public TaskDto create(@Valid @RequestBody CreateTaskRequest req) {
        return taskService.create(req);
    }

    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @GetMapping("/{taskId}")
    public TaskDto getById(@PathVariable UUID taskId) {
        return taskService.getById(taskId);
    }

    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @PutMapping("/{taskId}")
    public TaskDto update(@PathVariable UUID taskId, @Valid @RequestBody UpdateTaskRequest req) {
        return taskService.update(taskId, req);
    }

    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @DeleteMapping("/{taskId}")
    public ResponseEntity<Void> delete(@PathVariable UUID taskId) {
        taskService.delete(taskId);
        return ResponseEntity.ok().build();
    }

    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @PatchMapping("/{taskId}/column")
    public TaskDto move(@PathVariable UUID taskId, @Valid @RequestBody MoveTaskRequest req) {
        return taskService.move(taskId, req);
    }

    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @PatchMapping("/{taskId}/agent")
    public TaskDto selectAgent(@PathVariable UUID taskId, @Valid @RequestBody SelectAgentRequest req) {
        return taskService.selectAgent(taskId, req);
    }

    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @PatchMapping("/{taskId}/assign")
    public TaskDto assign(@PathVariable UUID taskId, @Valid @RequestBody AssignTaskRequest req) {
        return taskService.assign(taskId, req);
    }

    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @PatchMapping("/{taskId}/unassign")
    public TaskDto unassign(@PathVariable UUID taskId) {
        return taskService.unassign(taskId);
    }

    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @PostMapping("/{taskId}/watchers")
    public TaskDto addWatcher(@PathVariable UUID taskId, @RequestBody AssignTaskRequest req) {
        return taskService.addWatcher(taskId, req.userId());
    }

    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @DeleteMapping("/{taskId}/watchers/{userId}")
    public TaskDto removeWatcher(@PathVariable UUID taskId, @PathVariable UUID userId) {
        return taskService.removeWatcher(taskId, userId);
    }

    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @PostMapping("/{taskId}/comments")
    public TaskCommentDto addComment(@PathVariable UUID taskId, @Valid @RequestBody AddCommentRequest req,
                                     Authentication auth) {
        return taskService.addComment(taskId, (UUID) auth.getPrincipal(), req);
    }

    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @PostMapping("/{taskId}/agent-message")
    public com.actor.work.agent.TaskAgentResultDto agentMessage(@PathVariable UUID taskId,
                                       @Valid @RequestBody AgentMessageRequest req,
                                       Authentication auth) {
        return taskService.sendAgentMessage(taskId, req.userMessage(), req.documentIds(), (UUID) auth.getPrincipal());
    }

    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @PostMapping(value = "/{taskId}/agent-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter agentStream(@PathVariable UUID taskId,
                                   @RequestBody AgentMessageRequest req,
                                   Authentication auth) {
        SseEmitter emitter = new SseEmitter(120_000L);
        agentMessageService.processMessageStream(
                taskId, req.userMessage(), req.documentIds(), (UUID) auth.getPrincipal(), emitter);
        return emitter;
    }

    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @PostMapping("/{taskId}/coder-action")
    public CoderActionResultDto coderAction(@PathVariable UUID taskId,
                                             @Valid @RequestBody CoderActionRequest req,
                                             Authentication auth) {
        return taskService.triggerCoderAction(taskId, req, (UUID) auth.getPrincipal());
    }

    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @PostMapping("/{taskId}/approve-design")
    public TaskDto approveDesign(@PathVariable UUID taskId) {
        return taskService.approveDesign(taskId);
    }

    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @PostMapping("/{taskId}/approve-merge")
    public TaskDto approveMerge(@PathVariable UUID taskId,
                                @Valid @RequestBody ApproveMergeRequest req,
                                Authentication auth) {
        UUID approverId = auth != null && auth.getPrincipal() instanceof UUID id ? id : null;
        return taskService.approveMerge(taskId, req, approverId);
    }

    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @PostMapping("/{taskId}/kb-action")
    public KnowledgeBaseResultDto kbAction(@PathVariable UUID taskId, Authentication auth) {
        return taskService.triggerKnowledgeBaseAction(taskId, (UUID) auth.getPrincipal());
    }

    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @PostMapping(value = "/{taskId}/run-pipeline", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter runPipeline(@PathVariable UUID taskId,
                                   @RequestBody(required = false) RunPipelineRequest req,
                                   Authentication auth) {
        SseEmitter emitter = new SseEmitter(600_000L);
        TaskColumn startColumn = req != null ? req.startColumn() : null;
        TaskColumn stopBefore = req != null ? req.stopBefore() : null;
        pipelineService.runPipeline(taskId, startColumn, stopBefore, (UUID) auth.getPrincipal(), emitter);
        return emitter;
    }

    @PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
    @DeleteMapping("/{taskId}/pipeline")
    public ResponseEntity<Void> cancelPipeline(@PathVariable UUID taskId) {
        pipelineService.cancel(taskId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/generate-title")
    public Map<String, String> generateTitle(@Valid @RequestBody GenerateTitleRequest req,
                                             Authentication auth) {
        String title = titleGenerationService.generate(req.description(), (UUID) auth.getPrincipal());
        return Map.of("title", title);
    }
}
