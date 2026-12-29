package com.actor.collaboration.document;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface DocumentLinkRepository extends JpaRepository<DocumentLink, DocumentLinkId> {

    @Query("SELECT dl FROM DocumentLink dl JOIN FETCH dl.targetDoc WHERE dl.id.sourceDocId = :sourceDocId")
    List<DocumentLink> findBySourceDocId(@Param("sourceDocId") UUID sourceDocId);

    @Query("SELECT dl FROM DocumentLink dl JOIN FETCH dl.sourceDoc WHERE dl.id.targetDocId = :targetDocId")
    List<DocumentLink> findByTargetDocId(@Param("targetDocId") UUID targetDocId);

    @Modifying
    @Query("DELETE FROM DocumentLink dl WHERE dl.id.sourceDocId = :sourceDocId")
    void deleteBySourceDocId(@Param("sourceDocId") UUID sourceDocId);

    // One-shot count for all docs in the list (avoids N+1 on DocLib list view)
    @Query("SELECT dl.id.sourceDocId, COUNT(dl) FROM DocumentLink dl WHERE dl.id.sourceDocId IN :docIds GROUP BY dl.id.sourceDocId")
    List<Object[]> countBySourceDocIds(@Param("docIds") List<UUID> docIds);
}
