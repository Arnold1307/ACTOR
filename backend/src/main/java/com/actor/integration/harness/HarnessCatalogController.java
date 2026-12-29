package com.actor.integration.harness;

import jakarta.validation.Valid;
import com.actor.integration.vcs.GitHubWorkflowJob;
import com.actor.integration.vcs.GitHubWorkflowRun;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.util.List;

@RestController
@RequestMapping("/api/v1/teams/{teamId}/harnesses")
public class HarnessCatalogController {
    private final HarnessCatalogService service;

    public HarnessCatalogController(HarnessCatalogService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public HarnessCatalog getCatalog(
            @PathVariable UUID teamId,
            @RequestParam UUID connectionId,
            Authentication authentication
    ) {
        return service.getCatalog(teamId, connectionId, (UUID) authentication.getPrincipal());
    }

    @GetMapping("/{harnessId}/runs")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public List<GitHubWorkflowRun> getRuns(
            @PathVariable UUID teamId,
            @PathVariable String harnessId,
            @RequestParam UUID connectionId,
            Authentication authentication
    ) {
        return service.getRuns(teamId, harnessId, connectionId, (UUID) authentication.getPrincipal());
    }

    @GetMapping("/{harnessId}/runs/{runId}/jobs")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public List<GitHubWorkflowJob> getRunJobs(
            @PathVariable UUID teamId,
            @PathVariable String harnessId,
            @PathVariable long runId,
            @RequestParam UUID connectionId,
            Authentication authentication
    ) {
        return service.getRunJobs(teamId, harnessId, runId, connectionId, (UUID) authentication.getPrincipal());
    }

    @PostMapping("/proposals")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public HarnessProposalResponse propose(
            @PathVariable UUID teamId,
            @Valid @RequestBody CreateHarnessProposalRequest request,
            Authentication authentication
    ) {
        return service.createProposal(teamId, (UUID) authentication.getPrincipal(), request);
    }
}
