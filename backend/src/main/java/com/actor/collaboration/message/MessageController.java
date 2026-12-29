package com.actor.collaboration.message;

import com.actor.collaboration.message.CreateMessageRequest;
import com.actor.collaboration.message.MessageDto;
import com.actor.collaboration.message.UnreadCountDto;
import com.actor.collaboration.message.MessageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teams/{teamId}/messages")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @GetMapping
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public List<MessageDto> getAll(@PathVariable UUID teamId) {
        return messageService.getAll(teamId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public MessageDto send(@PathVariable UUID teamId,
                           @Valid @RequestBody CreateMessageRequest req,
                           Authentication auth) {
        return messageService.send(teamId, (UUID) auth.getPrincipal(), req);
    }

    @GetMapping("/unread-count")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public UnreadCountDto getUnreadCount(@PathVariable UUID teamId, Authentication auth) {
        return new UnreadCountDto(messageService.getUnreadCount(teamId, (UUID) auth.getPrincipal()));
    }

    @PostMapping("/mark-read")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public void markAllRead(@PathVariable UUID teamId, Authentication auth) {
        messageService.markAllRead(teamId, (UUID) auth.getPrincipal());
    }
}
