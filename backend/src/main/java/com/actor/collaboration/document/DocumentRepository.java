package com.actor.collaboration.document;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DocumentRepository extends JpaRepository<Document, UUID> {

    @Query("""
        SELECT d FROM Document d WHERE d.team.id = :teamId
        AND (d.scope != 'PERSONAL' OR d.createdBy.id = :userId)
        ORDER BY d.createdAt DESC
    """)
    List<Document> findVisibleByTeam(@Param("teamId") UUID teamId, @Param("userId") UUID userId);

    long countByTeamId(UUID teamId);

    @Query("SELECT d FROM Document d WHERE d.team.id = :teamId")
    List<Document> findAllByTeamId(@Param("teamId") UUID teamId);

    @Query("""
        SELECT d FROM Document d
        WHERE d.team.id = :teamId AND LOWER(d.title) = LOWER(:title)
        AND (d.scope != 'PERSONAL' OR d.createdBy.id = :userId)
        ORDER BY d.createdAt ASC
    """)
    List<Document> findByTitleIgnoreCaseAndTeamId(
            @Param("teamId") UUID teamId,
            @Param("title") String title,
            @Param("userId") UUID userId);

    @Query("SELECT d FROM Document d WHERE d.id IN :ids")
    List<Document> findAllByIdIn(@Param("ids") List<UUID> ids);
}
