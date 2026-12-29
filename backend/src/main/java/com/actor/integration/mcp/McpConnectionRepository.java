package com.actor.integration.mcp;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface McpConnectionRepository extends JpaRepository<McpConnection, UUID> {
    List<McpConnection> findByTeamIdAndIsActiveTrue(UUID teamId);
    List<McpConnection> findByTeamIdAndUserIdAndIsActiveTrue(UUID teamId, UUID userId);
}
