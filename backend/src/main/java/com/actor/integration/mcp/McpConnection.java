package com.actor.integration.mcp;

import com.actor.team.Team;
import com.actor.identity.user.User;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "mcp_connections")
public class McpConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(nullable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(nullable = true)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private McpProvider provider;

    @Column(nullable = false)
    private String name;

    private String serverUrl;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String personalToken;

    private boolean isActive = true;

    private Instant lastTestedAt;

    private Boolean lastTestOk;

    public McpConnection() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Team getTeam() { return team; }
    public void setTeam(Team team) { this.team = team; }

    public McpProvider getProvider() { return provider; }
    public void setProvider(McpProvider provider) { this.provider = provider; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getServerUrl() { return serverUrl; }
    public void setServerUrl(String serverUrl) { this.serverUrl = serverUrl; }

    public String getPersonalToken() { return personalToken; }
    public void setPersonalToken(String personalToken) { this.personalToken = personalToken; }

    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { this.isActive = active; }

    public Instant getLastTestedAt() { return lastTestedAt; }
    public void setLastTestedAt(Instant lastTestedAt) { this.lastTestedAt = lastTestedAt; }

    public Boolean getLastTestOk() { return lastTestOk; }
    public void setLastTestOk(Boolean lastTestOk) { this.lastTestOk = lastTestOk; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
}
