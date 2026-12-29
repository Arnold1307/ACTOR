package com.actor.work.agent;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AgentNotificationRepository extends JpaRepository<AgentNotification, UUID> {

    List<AgentNotification> findByTargetUserIdOrderByCreatedAtDesc(UUID userId);

    List<AgentNotification> findByTargetUserIdAndTeamIdOrderByCreatedAtAsc(UUID userId, UUID teamId);

    List<AgentNotification> findByTargetUserIdAndReadFalseOrderByCreatedAtDesc(UUID userId);

    long countByTargetUserIdAndReadFalse(UUID userId);
}
