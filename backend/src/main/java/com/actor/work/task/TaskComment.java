package com.actor.work.task;

import com.actor.identity.user.User;
import com.actor.work.agent.Agent;
import jakarta.persistence.*;
import jakarta.persistence.PrePersist;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "task_comments")
public class TaskComment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(nullable = false)
    private Task task;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CommentAuthorType authorType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn
    private User author;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn
    private Agent agent;

    private Instant createdAt;

    public TaskComment() {}

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Task getTask() { return task; }
    public void setTask(Task task) { this.task = task; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public CommentAuthorType getAuthorType() { return authorType; }
    public void setAuthorType(CommentAuthorType authorType) { this.authorType = authorType; }

    public User getAuthor() { return author; }
    public void setAuthor(User author) { this.author = author; }

    public Agent getAgent() { return agent; }
    public void setAgent(Agent agent) { this.agent = agent; }

    public Instant getCreatedAt() { return createdAt; }
}
