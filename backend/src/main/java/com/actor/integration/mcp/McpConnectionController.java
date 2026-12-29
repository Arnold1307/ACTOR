package com.actor.integration.mcp;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teams/{teamId}/mcp")
public class McpConnectionController {

    private final McpConnectionService mcpService;

    public McpConnectionController(McpConnectionService mcpService) {
        this.mcpService = mcpService;
    }

    @GetMapping
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public List<McpConnectionDto> getAll(@PathVariable UUID teamId, Authentication auth) {
        return mcpService.getAll(teamId, (UUID) auth.getPrincipal());
    }

    @PostMapping
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public McpConnectionDto create(@PathVariable UUID teamId, Authentication auth,
                                   @Valid @RequestBody CreateMcpConnectionRequest req) {
        return mcpService.create(teamId, (UUID) auth.getPrincipal(), req);
    }

    @DeleteMapping("/{connectionId}")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public ResponseEntity<Void> delete(@PathVariable UUID teamId, @PathVariable UUID connectionId,
                                       Authentication auth) {
        mcpService.delete(teamId, connectionId, (UUID) auth.getPrincipal());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{connectionId}/test")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public McpTestResultDto test(@PathVariable UUID teamId, @PathVariable UUID connectionId,
                                 Authentication auth) {
        return mcpService.test(teamId, connectionId, (UUID) auth.getPrincipal());
    }
}
