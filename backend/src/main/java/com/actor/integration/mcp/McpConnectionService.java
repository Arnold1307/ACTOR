package com.actor.integration.mcp;

import com.actor.identity.user.User;
import com.actor.identity.user.UserRepository;
import com.actor.team.Team;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.exception.UnauthorizedException;
import com.actor.team.TeamRepository;
import com.actor.shared.mapper.DtoMapper;
import com.actor.integration.vcs.GitHubClient;
import com.actor.integration.vcs.GitLabClient;
import com.actor.shared.service.EncryptionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class McpConnectionService {

    private static final Logger log = LoggerFactory.getLogger(McpConnectionService.class);

    private final McpConnectionRepository mcpRepository;
    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final EncryptionService encryptionService;
    private final GitHubClient gitHubClient;
    private final GitLabClient gitLabClient;
    private final DtoMapper mapper;

    public McpConnectionService(McpConnectionRepository mcpRepository, TeamRepository teamRepository,
                                UserRepository userRepository, EncryptionService encryptionService,
                                GitHubClient gitHubClient, GitLabClient gitLabClient, DtoMapper mapper) {
        this.mcpRepository = mcpRepository;
        this.teamRepository = teamRepository;
        this.userRepository = userRepository;
        this.encryptionService = encryptionService;
        this.gitHubClient = gitHubClient;
        this.gitLabClient = gitLabClient;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<McpConnectionDto> getAll(UUID teamId, UUID userId) {
        return mcpRepository.findByTeamIdAndUserIdAndIsActiveTrue(teamId, userId).stream()
                .map(mapper::toMcpConnectionDto).toList();
    }

    @Transactional
    public McpConnectionDto create(UUID teamId, UUID userId, CreateMcpConnectionRequest req) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        McpConnection conn = new McpConnection();
        conn.setTeam(team);
        conn.setUser(user);
        conn.setProvider(req.provider());
        conn.setName(req.name());
        conn.setServerUrl(req.serverUrl());
        conn.setPersonalToken(encryptionService.encrypt(req.personalToken()));
        return mapper.toMcpConnectionDto(mcpRepository.save(conn));
    }

    @Transactional
    public void delete(UUID teamId, UUID connectionId, UUID userId) {
        McpConnection conn = mcpRepository.findById(connectionId)
                .orElseThrow(() -> new ResourceNotFoundException("MCP connection not found"));
        if (!conn.getTeam().getId().equals(teamId)) {
            throw new UnauthorizedException("Connection does not belong to this team");
        }
        if (conn.getUser() == null || !conn.getUser().getId().equals(userId)) {
            throw new UnauthorizedException("Not your connection");
        }
        mcpRepository.delete(conn);
    }

    @Transactional
    public McpTestResultDto test(UUID teamId, UUID connectionId, UUID userId) {
        McpConnection conn = mcpRepository.findById(connectionId)
                .orElseThrow(() -> new ResourceNotFoundException("MCP connection not found"));
        if (!conn.getTeam().getId().equals(teamId)) {
            throw new UnauthorizedException("Connection does not belong to this team");
        }
        if (conn.getUser() == null || !conn.getUser().getId().equals(userId)) {
            throw new UnauthorizedException("Not your connection");
        }
        String token = encryptionService.decrypt(conn.getPersonalToken());
        boolean ok = switch (conn.getProvider()) {
            case GITHUB -> gitHubClient.testConnection(null, token);
            case GITLAB -> gitLabClient.testConnection(null, token);
            case JIRA, OBSIDIAN, CUSTOM, COMPANY_MCP, COMPANY_BRAIN -> testCustomConnection(conn.getServerUrl());
        };

        conn.setLastTestedAt(Instant.now());
        conn.setLastTestOk(ok);
        mcpRepository.save(conn);

        return new McpTestResultDto(ok, ok ? "Connection successful" : "Connection failed");
    }

    private boolean testCustomConnection(String serverUrl) {
        if (serverUrl == null || serverUrl.isBlank()) return false;
        try {
            java.net.HttpURLConnection connection = (java.net.HttpURLConnection)
                    java.net.URI.create(serverUrl).toURL().openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(5000);
            int code = connection.getResponseCode();
            return code >= 200 && code < 300;
        } catch (Exception e) {
            log.warn("Custom connection test failed: {}", e.getMessage());
            return false;
        }
    }
}
