package com.actor.work.agent;

import com.actor.work.agent.AgentDto;
import com.actor.work.agent.CreateAgentRequest;
import com.actor.work.agent.UpdateAgentRequest;
import com.actor.work.agent.AgentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/agents")
public class AgentController {

    private final AgentService agentService;

    public AgentController(AgentService agentService) {
        this.agentService = agentService;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public List<AgentDto> getAll() {
        return agentService.getAll();
    }

    @GetMapping("/admin/all")
    @PreAuthorize("hasRole('ADMIN')")
    public List<AgentDto> getAllForAdmin() {
        return agentService.getAllForAdmin();
    }

    @PatchMapping("/{agentId}/active")
    @PreAuthorize("hasRole('ADMIN')")
    public AgentDto toggleActive(@PathVariable UUID agentId) {
        return agentService.toggleActive(agentId);
    }

    @GetMapping("/{agentId}")
    @PreAuthorize("isAuthenticated()")
    public AgentDto getById(@PathVariable UUID agentId) {
        return agentService.getById(agentId);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public AgentDto create(@Valid @RequestBody CreateAgentRequest req) {
        return agentService.create(req);
    }

    @PutMapping("/{agentId}")
    @PreAuthorize("hasRole('ADMIN')")
    public AgentDto update(@PathVariable UUID agentId, @Valid @RequestBody UpdateAgentRequest req) {
        return agentService.update(agentId, req);
    }

    @DeleteMapping("/{agentId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deactivate(@PathVariable UUID agentId) {
        agentService.deactivate(agentId);
        return ResponseEntity.ok().build();
    }
}
