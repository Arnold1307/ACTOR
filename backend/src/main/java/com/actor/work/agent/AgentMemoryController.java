package com.actor.work.agent;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teams/{teamId}/memories")
public class AgentMemoryController {

    private final AgentMemoryService memoryService;

    public AgentMemoryController(AgentMemoryService memoryService) {
        this.memoryService = memoryService;
    }

    @GetMapping
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public List<AgentMemoryDto> getAll(@PathVariable UUID teamId,
                                        @RequestParam(required = false) AgentRole agentRole) {
        return memoryService.getMemories(teamId, agentRole);
    }

    @PostMapping
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    @ResponseStatus(HttpStatus.CREATED)
    public AgentMemoryDto save(@PathVariable UUID teamId,
                                @Valid @RequestBody SaveMemoryRequest req) {
        return memoryService.saveMemory(teamId, req);
    }

    @PatchMapping("/{memoryId}/pin")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public AgentMemoryDto togglePin(@PathVariable UUID teamId, @PathVariable UUID memoryId) {
        return memoryService.togglePin(memoryId);
    }

    @DeleteMapping("/{memoryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@teamSecurity.isScrumMasterOrAdmin(#teamId, authentication)")
    public void delete(@PathVariable UUID teamId, @PathVariable UUID memoryId) {
        memoryService.deleteMemory(memoryId);
    }
}
