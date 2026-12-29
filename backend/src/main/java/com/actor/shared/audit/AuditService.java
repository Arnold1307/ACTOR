package com.actor.shared.audit;

import com.actor.identity.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class AuditService {

    private final AuditEventRepository repository;
    private final UserRepository userRepository;

    public AuditService(AuditEventRepository repository, UserRepository userRepository) {
        this.repository = repository;
        this.userRepository = userRepository;
    }

    @Async
    public void log(UUID teamId, UUID userId, String action, String entityType,
                    UUID entityId, Map<String, Object> details) {
        AuditEvent event = new AuditEvent();
        event.setTeamId(teamId);
        event.setUserId(userId);
        event.setAction(action);
        event.setEntityType(entityType);
        event.setEntityId(entityId);
        event.setDetails(details);
        repository.save(event);
    }

    @Transactional(readOnly = true)
    public Page<AuditEventDto> query(UUID teamId, UUID userId, String action,
                                      Instant from, Instant to, int page, int size) {
        Page<AuditEvent> events = repository.findFiltered(
                teamId, userId, action, from, to,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        return events.map(this::toDto);
    }

    private AuditEventDto toDto(AuditEvent e) {
        String username = e.getUserId() != null
                ? userRepository.findById(e.getUserId())
                        .map(u -> u.getUsername()).orElse(null)
                : null;
        return new AuditEventDto(e.getId(), e.getTeamId(), e.getUserId(), username,
                e.getAction(), e.getEntityType(), e.getEntityId(), e.getDetails(), e.getCreatedAt());
    }
}
