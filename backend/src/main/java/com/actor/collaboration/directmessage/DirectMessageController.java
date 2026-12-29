package com.actor.collaboration.directmessage;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teams/{teamId}/direct-messages")
public class DirectMessageController {

    private final DirectMessageService dmService;

    public DirectMessageController(DirectMessageService dmService) {
        this.dmService = dmService;
    }

    @GetMapping("/conversations")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public List<DirectConversationDto> getConversations(@PathVariable UUID teamId,
                                                        Authentication auth) {
        return dmService.getConversations(teamId, (UUID) auth.getPrincipal());
    }

    @GetMapping("/{partnerId}")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public List<DirectMessageDto> getConversation(@PathVariable UUID teamId,
                                                   @PathVariable UUID partnerId,
                                                   Authentication auth) {
        return dmService.getConversation(teamId, (UUID) auth.getPrincipal(), partnerId);
    }

    @PostMapping("/{receiverId}")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public DirectMessageDto send(@PathVariable UUID teamId,
                                  @PathVariable UUID receiverId,
                                  @Valid @RequestBody SendDirectMessageRequest req,
                                  Authentication auth) {
        return dmService.send(teamId, (UUID) auth.getPrincipal(), receiverId, req);
    }
}
