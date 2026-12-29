package com.actor.integration.rag;

import com.actor.collaboration.document.ContentChunk;
import com.actor.work.backlog.BacklogRepository;
import com.actor.work.sprint.Sprint;
import com.actor.work.sprint.SprintRepository;
import com.actor.work.task.Task;
import com.actor.work.task.TaskComment;
import com.actor.work.task.TaskCommentRepository;
import com.actor.work.task.TaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class RagContextBuilder {

    private static final Logger log = LoggerFactory.getLogger(RagContextBuilder.class);

    private final EmbeddingService embeddingService;
    private final EmbeddingDocumentRepository embeddingRepository;
    private final SprintRepository sprintRepository;
    private final BacklogRepository backlogRepository;
    private final TaskRepository taskRepository;
    private final TaskCommentRepository taskCommentRepository;

    public RagContextBuilder(EmbeddingService embeddingService,
                              EmbeddingDocumentRepository embeddingRepository,
                              SprintRepository sprintRepository,
                              BacklogRepository backlogRepository,
                              TaskRepository taskRepository,
                              TaskCommentRepository taskCommentRepository) {
        this.embeddingService = embeddingService;
        this.embeddingRepository = embeddingRepository;
        this.sprintRepository = sprintRepository;
        this.backlogRepository = backlogRepository;
        this.taskRepository = taskRepository;
        this.taskCommentRepository = taskCommentRepository;
    }

    public String retrieveContext(String query, UUID teamId, int limit) {
        float[] queryVector = embeddingService.embed(query);
        if (queryVector.length == 0) {
            log.warn("No embedding generated — proceeding without RAG context");
            return "";
        }

        List<Object[]> results = embeddingRepository.findSimilar(toVectorString(queryVector), teamId, limit);
        StringBuilder context = new StringBuilder();

        for (Object[] row : results) {
            String sourceType = (String) row[2];
            UUID sourceId = (UUID) row[3];
            String content = (String) row[1];
            String sectionTitle = row.length > 6 ? (String) row[6] : null;

            context.append("[Quelle: ").append(sourceType).append(" #").append(sourceId);
            if (sectionTitle != null && !sectionTitle.isBlank()) {
                context.append(" (").append(sectionTitle).append(")");
            }
            context.append("] ").append(content).append("\n\n");
        }

        return context.toString();
    }

    public void indexDocument(String content, EmbeddingSourceType sourceType, UUID sourceId, UUID teamId) {
        float[] embedding = embeddingService.embed(content);
        if (embedding.length == 0) return;

        EmbeddingDocument doc = new EmbeddingDocument();
        doc.setContent(content);
        doc.setSourceType(sourceType);
        doc.setSourceId(sourceId);
        doc.setTeamId(teamId);
        doc.setEmbedding(embedding);
        embeddingRepository.save(doc);
    }

    /**
     * Indexes Markdown sections as separate embeddings for improved RAG granularity.
     * All chunks share the same sourceId (document UUID) but differ by chunkIndex and sectionTitle.
     */
    public void indexChunks(List<ContentChunk> chunks, EmbeddingSourceType sourceType,
                             UUID sourceId, UUID teamId) {
        for (ContentChunk chunk : chunks) {
            if (chunk.content() == null || chunk.content().isBlank()) continue;
            float[] embedding = embeddingService.embed(chunk.content());
            if (embedding.length == 0) continue;

            EmbeddingDocument doc = new EmbeddingDocument();
            doc.setContent(chunk.content());
            doc.setSourceType(sourceType);
            doc.setSourceId(sourceId);
            doc.setTeamId(teamId);
            doc.setEmbedding(embedding);
            doc.setChunkIndex(chunk.chunkIndex());
            doc.setSectionTitle(chunk.sectionTitle());
            embeddingRepository.save(doc);
        }
    }

    @Transactional
    public void reindexTeam(UUID teamId) {
        embeddingRepository.deleteByTeamId(teamId);
        log.info("Cleared embeddings for team {}", teamId);

        List<Task> allTasks = new ArrayList<>();

        List<Sprint> sprints = sprintRepository.findByTeamIdOrderByStartDateDesc(teamId);
        for (Sprint sprint : sprints) {
            allTasks.addAll(taskRepository.findBySprintId(sprint.getId()));
        }

        backlogRepository.findByTeamId(teamId).ifPresent(backlog -> {
            allTasks.addAll(taskRepository.findByBacklogId(backlog.getId()));
        });

        for (Task task : allTasks) {
            String taskContent = task.getTitle();
            if (task.getDescription() != null) taskContent += "\n" + task.getDescription();
            indexDocument(taskContent, EmbeddingSourceType.TASK, task.getId(), teamId);

            List<TaskComment> comments = taskCommentRepository.findByTaskId(task.getId());
            for (TaskComment comment : comments) {
                indexDocument(comment.getContent(), EmbeddingSourceType.TASK_COMMENT, comment.getId(), teamId);
            }
        }

        log.info("Re-indexed {} tasks for team {}", allTasks.size(), teamId);
    }

    private static String toVectorString(float[] v) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < v.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(v[i]);
        }
        return sb.append(']').toString();
    }
}
