package com.actor.integration.rag;

import com.actor.collaboration.document.ContentChunk;
import com.actor.integration.rag.EmbeddingSourceType;
import com.actor.integration.rag.RagContextBuilder;
import com.actor.integration.rag.EmbeddingDocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class RagIndexingService {

    private static final Logger log = LoggerFactory.getLogger(RagIndexingService.class);

    private final RagContextBuilder ragContextBuilder;
    private final EmbeddingDocumentRepository embeddingRepository;

    public RagIndexingService(RagContextBuilder ragContextBuilder,
                               EmbeddingDocumentRepository embeddingRepository) {
        this.ragContextBuilder = ragContextBuilder;
        this.embeddingRepository = embeddingRepository;
    }

    @Async
    public void indexTaskAsync(UUID taskId, String content, UUID teamId) {
        try {
            ragContextBuilder.indexDocument(content, EmbeddingSourceType.TASK, taskId, teamId);
        } catch (Exception e) {
            log.warn("RAG task indexing failed for {}: {}", taskId, e.getMessage());
        }
    }

    @Async
    public void indexCommentAsync(UUID commentId, String content, UUID teamId) {
        try {
            ragContextBuilder.indexDocument(content, EmbeddingSourceType.TASK_COMMENT, commentId, teamId);
        } catch (Exception e) {
            log.warn("RAG comment indexing failed for {}: {}", commentId, e.getMessage());
        }
    }

    @Async
    @org.springframework.transaction.annotation.Transactional
    public void reindexTaskAsync(UUID taskId, String content, UUID teamId) {
        try {
            embeddingRepository.deleteBySourceId(taskId);
            ragContextBuilder.indexDocument(content, EmbeddingSourceType.TASK, taskId, teamId);
        } catch (Exception e) {
            log.warn("RAG task re-indexing failed for {}: {}", taskId, e.getMessage());
        }
    }

    @Async
    public void indexDocumentAsync(UUID documentId, String content, UUID teamId) {
        try {
            ragContextBuilder.indexDocument(content, EmbeddingSourceType.DOCUMENT, documentId, teamId);
        } catch (Exception e) {
            log.warn("RAG document indexing failed for {}: {}", documentId, e.getMessage());
        }
    }

    @Async
    @org.springframework.transaction.annotation.Transactional
    public void reindexDocumentAsync(UUID documentId, String content, UUID teamId) {
        try {
            embeddingRepository.deleteBySourceId(documentId);
            ragContextBuilder.indexDocument(content, EmbeddingSourceType.DOCUMENT, documentId, teamId);
        } catch (Exception e) {
            log.warn("RAG document re-indexing failed for {}: {}", documentId, e.getMessage());
        }
    }

    @Async
    public void indexDocumentChunksAsync(UUID documentId, List<ContentChunk> chunks, UUID teamId) {
        try {
            ragContextBuilder.indexChunks(chunks, EmbeddingSourceType.DOCUMENT, documentId, teamId);
        } catch (Exception e) {
            log.warn("RAG chunk indexing failed for {}: {}", documentId, e.getMessage());
        }
    }

    @Async
    @org.springframework.transaction.annotation.Transactional
    public void reindexDocumentChunksAsync(UUID documentId, List<ContentChunk> chunks, UUID teamId) {
        try {
            embeddingRepository.deleteBySourceId(documentId);
            ragContextBuilder.indexChunks(chunks, EmbeddingSourceType.DOCUMENT, documentId, teamId);
        } catch (Exception e) {
            log.warn("RAG chunk re-indexing failed for {}: {}", documentId, e.getMessage());
        }
    }
}
