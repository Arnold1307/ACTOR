package com.actor.integration.rag;

import com.actor.integration.rag.EmbeddingDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.UUID;

public interface EmbeddingDocumentRepository extends JpaRepository<EmbeddingDocument, UUID> {

    @Query(value = """
        SELECT id, content, source_type, source_id, team_id, created_at, section_title,
               1 - (embedding <=> CAST(:queryVector AS vector)) AS similarity
        FROM embedding_documents
        WHERE team_id = :teamId AND embedding IS NOT NULL
        ORDER BY embedding <=> CAST(:queryVector AS vector)
        LIMIT :limit
        """, nativeQuery = true)
    List<Object[]> findSimilar(@Param("queryVector") String queryVector,
                               @Param("teamId") UUID teamId,
                               @Param("limit") int limit);

    @Modifying
    @Query("DELETE FROM EmbeddingDocument e WHERE e.teamId = :teamId")
    void deleteByTeamId(@Param("teamId") UUID teamId);

    @Modifying
    @Query("DELETE FROM EmbeddingDocument e WHERE e.sourceId = :sourceId")
    void deleteBySourceId(@Param("sourceId") UUID sourceId);
}
