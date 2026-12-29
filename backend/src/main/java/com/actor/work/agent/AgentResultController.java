package com.actor.work.agent;

import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tasks/{taskId}")
@PreAuthorize("@teamSecurity.canAccessTask(#taskId, authentication)")
public class AgentResultController {

    private final TaskAgentResultService agentResultService;
    private final PushCodeService pushCodeService;
    private final DevOpsAgentService devOpsAgentService;
    private final AgentNotificationRepository notificationRepository;
    private final CodeReviewService codeReviewService;

    public AgentResultController(TaskAgentResultService agentResultService,
                                  PushCodeService pushCodeService,
                                  DevOpsAgentService devOpsAgentService,
                                  AgentNotificationRepository notificationRepository,
                                  CodeReviewService codeReviewService) {
        this.agentResultService = agentResultService;
        this.pushCodeService = pushCodeService;
        this.devOpsAgentService = devOpsAgentService;
        this.notificationRepository = notificationRepository;
        this.codeReviewService = codeReviewService;
    }

    @GetMapping("/agent-results")
    public List<TaskAgentResultDto> getAllResults(@PathVariable UUID taskId) {
        return agentResultService.getAllForTask(taskId);
    }

    @GetMapping("/agent-result/{agentRole}")
    public ResponseEntity<TaskAgentResultDto> getResult(@PathVariable UUID taskId,
                                                         @PathVariable AgentRole agentRole) {
        TaskAgentResultDto dto = agentResultService.getForTaskAndRole(taskId, agentRole);
        return dto != null ? ResponseEntity.ok(dto) : ResponseEntity.notFound().build();
    }

    @PostMapping("/agent-result/push-code")
    public PushCodeResultDto pushCode(@PathVariable UUID taskId,
                                       @RequestBody(required = false) PushCodeRequest request,
                                       Authentication auth) {
        return pushCodeService.pushCode(taskId, request != null ? request : new PushCodeRequest(null),
                (UUID) auth.getPrincipal());
    }

    @PostMapping("/agent-result/push-docs")
    public TaskAgentResultDto pushDocs(@PathVariable UUID taskId,
                                        @RequestBody(required = false) PushDocsRequest request,
                                        Authentication auth) {
        return pushCodeService.pushDocs(taskId, request, (UUID) auth.getPrincipal());
    }

    @PostMapping("/devops/create-pr")
    public TaskAgentResultDto createPr(@PathVariable UUID taskId, Authentication auth) {
        return devOpsAgentService.createPullRequest(taskId, (UUID) auth.getPrincipal());
    }

    @GetMapping("/devops/pr-status")
    public ResponseEntity<TaskAgentResultDto> getPrStatus(@PathVariable UUID taskId) {
        TaskAgentResultDto dto = devOpsAgentService.getPrStatus(taskId);
        return dto != null ? ResponseEntity.ok(dto) : ResponseEntity.notFound().build();
    }

    @PostMapping("/review-pr")
    public TaskAgentResultDto reviewPr(@PathVariable UUID taskId,
                                        @RequestBody ReviewPrRequest req,
                                        Authentication auth) {
        return codeReviewService.reviewPr(taskId, req.prUrl(), (UUID) auth.getPrincipal());
    }

    record ReviewPrRequest(@NotBlank String prUrl) {}
}
