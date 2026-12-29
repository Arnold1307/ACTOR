package com.actor.work.agent;

import com.actor.identity.user.User;
import com.actor.team.Team;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "agent_chat_messages")
public class AgentChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String content;

    @Column(name = "from_agent", nullable = false)
    private boolean fromAgent;

    @Column(name = "referenced_task_id")
    private UUID referencedTaskId;

    @CreationTimestamp
    private Instant createdAt;

    public AgentChatMessage() {}

    public UUID getId() { return id; }

    public Team getTeam() { return team; }
    public void setTeam(Team team) { this.team = team; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public boolean isFromAgent() { return fromAgent; }
    public void setFromAgent(boolean fromAgent) { this.fromAgent = fromAgent; }

    public UUID getReferencedTaskId() { return referencedTaskId; }
    public void setReferencedTaskId(UUID referencedTaskId) { this.referencedTaskId = referencedTaskId; }

    public Instant getCreatedAt() { return createdAt; }
}
