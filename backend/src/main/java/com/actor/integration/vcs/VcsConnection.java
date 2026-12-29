package com.actor.integration.vcs;

import com.actor.team.Team;
import com.actor.identity.user.User;
import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "vcs_connections")
public class VcsConnection {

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
    private VcsProvider provider;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String repoUrl;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String accessToken;

    @Column(nullable = false)
    private String defaultBranch = "main";

    private boolean isActive = true;

    public VcsConnection() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Team getTeam() { return team; }
    public void setTeam(Team team) { this.team = team; }

    public VcsProvider getProvider() { return provider; }
    public void setProvider(VcsProvider provider) { this.provider = provider; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getRepoUrl() { return repoUrl; }
    public void setRepoUrl(String repoUrl) { this.repoUrl = repoUrl; }

    public String getAccessToken() { return accessToken; }
    public void setAccessToken(String accessToken) { this.accessToken = accessToken; }

    public String getDefaultBranch() { return defaultBranch; }
    public void setDefaultBranch(String defaultBranch) { this.defaultBranch = defaultBranch; }

    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { this.isActive = active; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
}
