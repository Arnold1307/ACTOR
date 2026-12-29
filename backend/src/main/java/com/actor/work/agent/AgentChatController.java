package com.actor.work.agent;

import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teams/{teamId}/agent-chat")
public class AgentChatController {

    private final AgentChatService agentChatService;

    public AgentChatController(AgentChatService agentChatService) {
        this.agentChatService = agentChatService;
    }

    @GetMapping
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public List<AgentChatEntryDto> getHistory(@PathVariable UUID teamId, Authentication auth) {
        return agentChatService.getHistory(teamId, (UUID) auth.getPrincipal());
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public SseEmitter stream(@PathVariable UUID teamId,
                             @Valid @RequestBody AgentChatRequest request,
                             Authentication auth) {
        SseEmitter emitter = new SseEmitter(120_000L);
        agentChatService.sendMessageStream(teamId, (UUID) auth.getPrincipal(), request, emitter);
        return emitter;
    }
}
