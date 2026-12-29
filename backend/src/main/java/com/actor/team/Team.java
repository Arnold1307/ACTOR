package com.actor.team;

import com.actor.identity.user.User;
import com.actor.work.backlog.Backlog;
import com.actor.work.sprint.Sprint;
import com.actor.integration.vcs.VcsConnection;
import com.actor.integration.mcp.McpConnection;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "teams")
public class Team {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    private String logoUrl;

    @CreationTimestamp
    private Instant createdAt;

    @ManyToMany(mappedBy = "teams")
    private Set<User> members = new HashSet<>();

    @OneToMany(mappedBy = "team", cascade = CascadeType.ALL)
    private List<Sprint> sprints = new ArrayList<>();

    @OneToOne(mappedBy = "team", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private Backlog backlog;

    @OneToMany(mappedBy = "team", fetch = FetchType.LAZY)
    private List<VcsConnection> vcsConnections = new ArrayList<>();

    @OneToMany(mappedBy = "team", fetch = FetchType.LAZY)
    private List<McpConnection> mcpConnections = new ArrayList<>();

    public Team() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getLogoUrl() { return logoUrl; }
    public void setLogoUrl(String logoUrl) { this.logoUrl = logoUrl; }

    public Instant getCreatedAt() { return createdAt; }

    public Set<User> getMembers() { return members; }
    public void setMembers(Set<User> members) { this.members = members; }

    public List<Sprint> getSprints() { return sprints; }
    public void setSprints(List<Sprint> sprints) { this.sprints = sprints; }

    public Backlog getBacklog() { return backlog; }
    public void setBacklog(Backlog backlog) { this.backlog = backlog; }

    public List<VcsConnection> getVcsConnections() { return vcsConnections; }
    public void setVcsConnections(List<VcsConnection> vcsConnections) { this.vcsConnections = vcsConnections; }

    public List<McpConnection> getMcpConnections() { return mcpConnections; }
    public void setMcpConnections(List<McpConnection> mcpConnections) { this.mcpConnections = mcpConnections; }
}
