package com.actor.work.agent;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaskAgentResultRepository extends JpaRepository<TaskAgentResult, UUID> {

    Optional<TaskAgentResult> findByTaskIdAndAgentRole(UUID taskId, AgentRole agentRole);

    List<TaskAgentResult> findAllByTaskId(UUID taskId);

    List<TaskAgentResult> findAllByAgentRole(AgentRole agentRole);

    @Query("SELECT r FROM TaskAgentResult r WHERE r.resultType = 'PR_STATUS'")
    List<TaskAgentResult> findAllPrStatusResults();
}
