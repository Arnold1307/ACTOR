package com.actor.work.agent;

import com.actor.work.agent.AgentRole;
import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "agents")
public class Agent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(unique = true, nullable = false)
    private AgentRole role;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String systemPrompt;

    @Column(columnDefinition = "TEXT")
    private String description;

    private String model;

    private boolean isActive = true;

    public Agent() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public AgentRole getRole() { return role; }
    public void setRole(AgentRole role) { this.role = role; }

    public String getSystemPrompt() { return systemPrompt; }
    public void setSystemPrompt(String systemPrompt) { this.systemPrompt = systemPrompt; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }

    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { this.isActive = active; }
}
