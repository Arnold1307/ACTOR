package com.actor.shared.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

public interface AuditEventRepository extends JpaRepository<AuditEvent, UUID> {

    @Query("""
            SELECT e FROM AuditEvent e
            WHERE (:teamId IS NULL OR e.teamId = :teamId)
              AND (:userId IS NULL OR e.userId = :userId)
              AND (:action IS NULL OR e.action = :action)
              AND (:from IS NULL OR e.createdAt >= :from)
              AND (:to IS NULL OR e.createdAt <= :to)
            ORDER BY e.createdAt DESC
            """)
    Page<AuditEvent> findFiltered(
            @Param("teamId") UUID teamId,
            @Param("userId") UUID userId,
            @Param("action") String action,
            @Param("from") Instant from,
            @Param("to") Instant to,
            Pageable pageable
    );
}
