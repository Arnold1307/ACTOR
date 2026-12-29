package com.actor.work.agent;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AgentMemoryRepository extends JpaRepository<AgentMemory, UUID> {
    List<AgentMemory> findByTeamIdAndAgentRoleOrderByPinnedDescCreatedAtDesc(UUID teamId, AgentRole agentRole);
    List<AgentMemory> findByTeamIdAndAgentRoleOrderByPinnedDescCreatedAtDesc(UUID teamId, AgentRole agentRole, Pageable pageable);
    List<AgentMemory> findByTeamIdOrderByCreatedAtDesc(UUID teamId);
}
