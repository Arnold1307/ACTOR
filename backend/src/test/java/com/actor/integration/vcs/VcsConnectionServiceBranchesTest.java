package com.actor.integration.vcs;

import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.exception.UnauthorizedException;
import com.actor.shared.mapper.DtoMapper;
import com.actor.shared.service.EncryptionService;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import com.actor.identity.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VcsConnectionServiceBranchesTest {

    @Mock VcsConnectionRepository vcsRepository;
    @Mock TeamRepository teamRepository;
    @Mock UserRepository userRepository;
    @Mock EncryptionService encryptionService;
    @Mock VcsClientFactory vcsClientFactory;
    @Mock DtoMapper mapper;
    @Mock VcsClient vcsClient;

    @InjectMocks VcsConnectionService service;

    UUID teamId = UUID.randomUUID();
    UUID connId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    VcsConnection conn;

    @BeforeEach
    void setup() {
        Team team = new Team();
        try {
            var f = Team.class.getDeclaredField("id"); f.setAccessible(true); f.set(team, teamId);
        } catch (Exception e) { throw new RuntimeException(e); }

        conn = new VcsConnection();
        try {
            var f = VcsConnection.class.getDeclaredField("id"); f.setAccessible(true); f.set(conn, connId);
            var tf = VcsConnection.class.getDeclaredField("team"); tf.setAccessible(true); tf.set(conn, team);
        } catch (Exception e) { throw new RuntimeException(e); }
        conn.setProvider(VcsProvider.GITHUB);
        conn.setRepoUrl("https://github.com/acme/repo");
        conn.setAccessToken("encrypted-token");
    }

    @Test
    void listBranches_returnsBranchesFromClient() {
        when(vcsRepository.findById(connId)).thenReturn(Optional.of(conn));
        when(encryptionService.decrypt("encrypted-token")).thenReturn("plain-token");
        when(vcsClientFactory.getClient(VcsProvider.GITHUB, "plain-token")).thenReturn(vcsClient);
        when(vcsClient.listBranches("https://github.com/acme/repo")).thenReturn(List.of("main", "develop", "feature/login"));

        List<String> result = service.listBranches(teamId, connId, userId);

        assertThat(result).containsExactly("main", "develop", "feature/login");
    }

    @Test
    void listBranches_throwsWhenConnectionNotFound() {
        when(vcsRepository.findById(connId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.listBranches(teamId, connId, userId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void listBranches_throwsWhenConnectionBelongsToDifferentTeam() {
        UUID otherTeamId = UUID.randomUUID();
        when(vcsRepository.findById(connId)).thenReturn(Optional.of(conn));

        assertThatThrownBy(() -> service.listBranches(otherTeamId, connId, userId))
                .isInstanceOf(UnauthorizedException.class);
    }
}
