package com.actor.collaboration.document;

import com.actor.team.Team;
import com.actor.identity.user.User;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "documents")
public class Document {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    private String fileUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false)
    private DocumentSourceType sourceType = DocumentSourceType.TEXT;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DocumentScope scope = DocumentScope.TEAM;

    @Column(name = "group_name")
    private String groupName;

    @Column(name = "folder_path")
    private String folderPath;

    @Column(nullable = false)
    private boolean retro = false;

    @Column(name = "retro_closed", nullable = false)
    private boolean retroClosed = false;

    @CreationTimestamp
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() { updatedAt = Instant.now(); }

    @PreUpdate
    protected void onUpdate() { updatedAt = Instant.now(); }

    public Document() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Team getTeam() { return team; }
    public void setTeam(Team team) { this.team = team; }

    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getFileUrl() { return fileUrl; }
    public void setFileUrl(String fileUrl) { this.fileUrl = fileUrl; }

    public DocumentSourceType getSourceType() { return sourceType; }
    public void setSourceType(DocumentSourceType sourceType) { this.sourceType = sourceType; }

    public DocumentScope getScope() { return scope; }
    public void setScope(DocumentScope scope) { this.scope = scope; }

    public String getGroupName() { return groupName; }
    public void setGroupName(String groupName) { this.groupName = groupName; }

    public String getFolderPath() { return folderPath; }
    public void setFolderPath(String folderPath) { this.folderPath = folderPath; }

    public boolean isRetro() { return retro; }
    public void setRetro(boolean retro) { this.retro = retro; }

    public boolean isRetroClosed() { return retroClosed; }
    public void setRetroClosed(boolean retroClosed) { this.retroClosed = retroClosed; }

    public Instant getCreatedAt() { return createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
