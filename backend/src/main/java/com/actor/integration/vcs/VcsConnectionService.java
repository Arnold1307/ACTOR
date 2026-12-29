package com.actor.integration.vcs;

import com.actor.identity.user.User;
import com.actor.identity.user.UserRepository;
import com.actor.team.Team;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.exception.UnauthorizedException;
import com.actor.team.TeamRepository;
import com.actor.shared.mapper.DtoMapper;
import com.actor.shared.service.EncryptionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class VcsConnectionService {

    private final VcsConnectionRepository vcsRepository;
    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final EncryptionService encryptionService;
    private final VcsClientFactory vcsClientFactory;
    private final DtoMapper mapper;

    public VcsConnectionService(VcsConnectionRepository vcsRepository, TeamRepository teamRepository,
                                UserRepository userRepository, EncryptionService encryptionService,
                                VcsClientFactory vcsClientFactory, DtoMapper mapper) {
        this.vcsRepository = vcsRepository;
        this.teamRepository = teamRepository;
        this.userRepository = userRepository;
        this.encryptionService = encryptionService;
        this.vcsClientFactory = vcsClientFactory;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<VcsConnectionDto> getAll(UUID teamId, UUID userId) {
        return vcsRepository.findByTeamIdAndUserIdAndIsActiveTrue(teamId, userId).stream()
                .map(mapper::toVcsConnectionDto).toList();
    }

    @Transactional
    public VcsConnectionDto create(UUID teamId, UUID userId, CreateVcsConnectionRequest req) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        VcsConnection conn = new VcsConnection();
        conn.setTeam(team);
        conn.setUser(user);
        conn.setProvider(req.provider());
        conn.setName(req.name());
        conn.setRepoUrl(req.repoUrl());
        conn.setAccessToken(encryptionService.encrypt(req.accessToken()));
        conn.setDefaultBranch(req.defaultBranch() != null ? req.defaultBranch() : "main");
        return mapper.toVcsConnectionDto(vcsRepository.save(conn));
    }

    @Transactional
    public VcsConnectionDto update(UUID connectionId, UUID userId, UpdateVcsConnectionRequest req) {
        VcsConnection conn = vcsRepository.findById(connectionId)
                .orElseThrow(() -> new ResourceNotFoundException("VCS connection not found"));
        if (conn.getUser() == null || !conn.getUser().getId().equals(userId)) {
            throw new UnauthorizedException("Not your connection");
        }
        if (req.name() != null) conn.setName(req.name());
        if (req.accessToken() != null) conn.setAccessToken(encryptionService.encrypt(req.accessToken()));
        if (req.defaultBranch() != null) conn.setDefaultBranch(req.defaultBranch());
        return mapper.toVcsConnectionDto(vcsRepository.save(conn));
    }

    @Transactional
    public void delete(UUID teamId, UUID connectionId, UUID userId) {
        VcsConnection conn = vcsRepository.findById(connectionId)
                .orElseThrow(() -> new ResourceNotFoundException("VCS connection not found"));
        if (!conn.getTeam().getId().equals(teamId)) {
            throw new UnauthorizedException("Connection does not belong to this team");
        }
        if (conn.getUser() == null || !conn.getUser().getId().equals(userId)) {
            throw new UnauthorizedException("Not your connection");
        }
        vcsRepository.delete(conn);
    }

    @Transactional(readOnly = true)
    public List<String> listBranches(UUID teamId, UUID connectionId, UUID userId) {
        VcsConnection conn = vcsRepository.findById(connectionId)
                .orElseThrow(() -> new ResourceNotFoundException("VCS connection not found"));
        if (!conn.getTeam().getId().equals(teamId)) {
            throw new UnauthorizedException("Connection does not belong to this team");
        }
        String decryptedToken = encryptionService.decrypt(conn.getAccessToken());
        VcsClient client = vcsClientFactory.getClient(conn.getProvider(), decryptedToken);
        return client.listBranches(conn.getRepoUrl());
    }

    @Transactional(readOnly = true)
    public VcsTestResultDto test(UUID teamId, UUID connectionId, UUID userId) {
        VcsConnection conn = vcsRepository.findById(connectionId)
                .orElseThrow(() -> new ResourceNotFoundException("VCS connection not found"));
        if (!conn.getTeam().getId().equals(teamId)) {
            throw new UnauthorizedException("Connection does not belong to this team");
        }
        if (conn.getUser() == null || !conn.getUser().getId().equals(userId)) {
            throw new UnauthorizedException("Not your connection");
        }
        String token = encryptionService.decrypt(conn.getAccessToken());
        VcsClient client = vcsClientFactory.getClient(conn.getProvider(), token);
        boolean ok = client.testConnection(conn.getRepoUrl(), token);
        return new VcsTestResultDto(ok, ok ? "Connection successful" : "Connection failed");
    }
}
