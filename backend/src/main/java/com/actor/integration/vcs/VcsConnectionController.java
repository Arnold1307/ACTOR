package com.actor.integration.vcs;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teams/{teamId}/vcs")
public class VcsConnectionController {

    private final VcsConnectionService vcsService;

    public VcsConnectionController(VcsConnectionService vcsService) {
        this.vcsService = vcsService;
    }

    @GetMapping
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public List<VcsConnectionDto> getAll(@PathVariable UUID teamId, Authentication auth) {
        return vcsService.getAll(teamId, (UUID) auth.getPrincipal());
    }

    @PostMapping
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public VcsConnectionDto create(@PathVariable UUID teamId, Authentication auth,
                                   @Valid @RequestBody CreateVcsConnectionRequest req) {
        return vcsService.create(teamId, (UUID) auth.getPrincipal(), req);
    }

    @PutMapping("/{connectionId}")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public VcsConnectionDto update(@PathVariable UUID teamId, @PathVariable UUID connectionId,
                                   Authentication auth, @Valid @RequestBody UpdateVcsConnectionRequest req) {
        return vcsService.update(connectionId, (UUID) auth.getPrincipal(), req);
    }

    @DeleteMapping("/{connectionId}")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public ResponseEntity<Void> delete(@PathVariable UUID teamId, @PathVariable UUID connectionId,
                                       Authentication auth) {
        vcsService.delete(teamId, connectionId, (UUID) auth.getPrincipal());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{connectionId}/test")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public VcsTestResultDto test(@PathVariable UUID teamId, @PathVariable UUID connectionId,
                                 Authentication auth) {
        return vcsService.test(teamId, connectionId, (UUID) auth.getPrincipal());
    }

    @GetMapping("/{connectionId}/branches")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public List<String> listBranches(@PathVariable UUID teamId,
                                     @PathVariable UUID connectionId,
                                     Authentication auth) {
        return vcsService.listBranches(teamId, connectionId, (UUID) auth.getPrincipal());
    }
}
