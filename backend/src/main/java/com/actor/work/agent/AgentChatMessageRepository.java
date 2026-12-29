package com.actor.work.agent;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AgentChatMessageRepository extends JpaRepository<AgentChatMessage, UUID> {

    List<AgentChatMessage> findByTeamIdAndUserIdOrderByCreatedAtAsc(UUID teamId, UUID userId);
}
