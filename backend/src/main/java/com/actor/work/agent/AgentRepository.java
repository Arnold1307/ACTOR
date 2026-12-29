package com.actor.work.agent;

import com.actor.work.agent.Agent;
import com.actor.work.agent.AgentRole;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AgentRepository extends JpaRepository<Agent, UUID> {
    List<Agent> findByIsActiveTrue();
    Optional<Agent> findByRole(AgentRole role);
}
