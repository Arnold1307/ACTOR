package com.actor.work.task;

import com.actor.collaboration.document.Document;
import com.actor.identity.user.User;
import com.actor.work.agent.Agent;
import com.actor.work.backlog.Backlog;
import com.actor.work.sprint.Sprint;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "tasks")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    private TaskPriority priority = TaskPriority.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(name = "column_name", nullable = false)
    private TaskColumn column = TaskColumn.REQUIREMENT_ENGINEER;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn
    private Sprint sprint;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn
    private Backlog backlog;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn
    private User assignee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "selected_agent_id")
    private Agent selectedAgent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id")
    private Document document;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Task parent;

    @OneToMany(mappedBy = "parent", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<Task> subtasks = new ArrayList<>();

    @Column(name = "design_approved", nullable = false)
    private boolean designApproved = false;

    @OneToMany(mappedBy = "task", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<TaskComment> comments = new ArrayList<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "task_watchers",
            joinColumns = @JoinColumn(name = "task_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id"))
    private Set<User> watchers = new HashSet<>();

    private Integer velocity;

    private Integer position;

    @CreationTimestamp
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() { updatedAt = Instant.now(); }

    @PreUpdate
    protected void onUpdate() { updatedAt = Instant.now(); }

    public Task() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public TaskPriority getPriority() { return priority; }
    public void setPriority(TaskPriority priority) { this.priority = priority; }

    public TaskColumn getColumn() { return column; }
    public void setColumn(TaskColumn column) { this.column = column; }

    public Sprint getSprint() { return sprint; }
    public void setSprint(Sprint sprint) { this.sprint = sprint; }

    public Backlog getBacklog() { return backlog; }
    public void setBacklog(Backlog backlog) { this.backlog = backlog; }

    public User getAssignee() { return assignee; }
    public void setAssignee(User assignee) { this.assignee = assignee; }

    public Agent getSelectedAgent() { return selectedAgent; }
    public void setSelectedAgent(Agent selectedAgent) { this.selectedAgent = selectedAgent; }

    public Task getParent() { return parent; }
    public void setParent(Task parent) { this.parent = parent; }

    public List<Task> getSubtasks() { return subtasks; }
    public void setSubtasks(List<Task> subtasks) { this.subtasks = subtasks; }

    public boolean isDesignApproved() { return designApproved; }
    public void setDesignApproved(boolean designApproved) { this.designApproved = designApproved; }

    public List<TaskComment> getComments() { return comments; }
    public void setComments(List<TaskComment> comments) { this.comments = comments; }

    public Document getDocument() { return document; }
    public void setDocument(Document document) { this.document = document; }

    public Set<User> getWatchers() { return watchers; }
    public void setWatchers(Set<User> watchers) { this.watchers = watchers; }

    public Instant getCreatedAt() { return createdAt; }

    public Integer getVelocity() { return velocity; }
    public void setVelocity(Integer velocity) { this.velocity = velocity; }

    public Integer getPosition() { return position; }
    public void setPosition(Integer position) { this.position = position; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
