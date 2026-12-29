package com.actor.work.backlog;

import com.actor.work.backlog.Backlog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface BacklogRepository extends JpaRepository<Backlog, UUID> {
    Optional<Backlog> findByTeamId(UUID teamId);
}
