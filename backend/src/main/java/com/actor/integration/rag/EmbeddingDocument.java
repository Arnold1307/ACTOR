package com.actor.integration.rag;

import com.actor.integration.rag.EmbeddingSourceType;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "embedding_documents")
public class EmbeddingDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EmbeddingSourceType sourceType;

    @Column(nullable = false)
    private UUID sourceId;

    @Column(nullable = false)
    private UUID teamId;

    @Column(columnDefinition = "vector(1536)")
    private float[] embedding;

    @Column(nullable = false)
    private int chunkIndex = 0;

    @Column(name = "section_title")
    private String sectionTitle;

    @CreationTimestamp
    private Instant createdAt;

    public EmbeddingDocument() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public EmbeddingSourceType getSourceType() { return sourceType; }
    public void setSourceType(EmbeddingSourceType sourceType) { this.sourceType = sourceType; }

    public UUID getSourceId() { return sourceId; }
    public void setSourceId(UUID sourceId) { this.sourceId = sourceId; }

    public UUID getTeamId() { return teamId; }
    public void setTeamId(UUID teamId) { this.teamId = teamId; }

    public float[] getEmbedding() { return embedding; }
    public void setEmbedding(float[] embedding) { this.embedding = embedding; }

    public int getChunkIndex() { return chunkIndex; }
    public void setChunkIndex(int chunkIndex) { this.chunkIndex = chunkIndex; }

    public String getSectionTitle() { return sectionTitle; }
    public void setSectionTitle(String sectionTitle) { this.sectionTitle = sectionTitle; }

    public Instant getCreatedAt() { return createdAt; }
}
