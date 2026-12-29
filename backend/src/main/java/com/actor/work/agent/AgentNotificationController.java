package com.actor.work.agent;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/agent-notifications")
public class AgentNotificationController {

    private final AgentNotificationRepository repository;

    public AgentNotificationController(AgentNotificationRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<AgentNotificationDto> getMyNotifications(Authentication auth) {
        UUID userId = (UUID) auth.getPrincipal();
        return repository.findByTargetUserIdOrderByCreatedAtDesc(userId)
                .stream().map(this::toDto).toList();
    }

    @GetMapping("/unread-count")
    public long getUnreadCount(Authentication auth) {
        return repository.countByTargetUserIdAndReadFalse((UUID) auth.getPrincipal());
    }

    @PostMapping("/{id}/mark-read")
    public ResponseEntity<Void> markRead(@PathVariable UUID id, Authentication auth) {
        repository.findById(id).ifPresent(n -> {
            if (n.getTargetUser().getId().equals(auth.getPrincipal())) {
                n.setRead(true);
                repository.save(n);
            }
        });
        return ResponseEntity.ok().build();
    }

    @PostMapping("/mark-all-read")
    public ResponseEntity<Void> markAllRead(Authentication auth) {
        UUID userId = (UUID) auth.getPrincipal();
        repository.findByTargetUserIdAndReadFalseOrderByCreatedAtDesc(userId).forEach(n -> {
            n.setRead(true);
            repository.save(n);
        });
        return ResponseEntity.ok().build();
    }

    private AgentNotificationDto toDto(AgentNotification n) {
        return new AgentNotificationDto(
                n.getId(),
                n.getTask().getId(),
                n.getTask().getTitle(),
                n.getAgentRole(),
                n.getMessage(),
                n.isRead(),
                n.getCreatedAt()
        );
    }
}
