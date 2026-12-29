package com.actor.integration.vcs;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface VcsConnectionRepository extends JpaRepository<VcsConnection, UUID> {
    List<VcsConnection> findByTeamIdAndIsActiveTrue(UUID teamId);
    List<VcsConnection> findByTeamIdAndUserIdAndIsActiveTrue(UUID teamId, UUID userId);
}
