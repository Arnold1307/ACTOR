package com.actor.integration.harness;

import com.actor.identity.user.User;
import com.actor.integration.vcs.GitHubWorkflowJob;
import com.actor.integration.vcs.GitHubWorkflowStep;
import com.actor.integration.vcs.GitHubWorkflowRun;
import com.actor.integration.vcs.VcsConnection;
import com.actor.integration.vcs.VcsConnectionRepository;
import com.actor.integration.vcs.VcsProvider;
import com.actor.shared.service.EncryptionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class HarnessCatalogServiceTest {
    private final VcsConnectionRepository connections = mock(VcsConnectionRepository.class);
    private final EncryptionService encryptionService = mock(EncryptionService.class);
    private final HarnessGitHubGateway github = mock(HarnessGitHubGateway.class);
    private final UUID teamId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID connectionId = UUID.randomUUID();
    private VcsConnection connection;
    private HarnessCatalogService service;

    @BeforeEach
    void setUp() {
        service = new HarnessCatalogService(connections, encryptionService, github, new ObjectMapper());
        connection = mock(VcsConnection.class);
        com.actor.team.Team team = mock(com.actor.team.Team.class);
        User user = mock(User.class);
        when(connections.findById(connectionId)).thenReturn(Optional.of(connection));
        when(connection.getTeam()).thenReturn(team);
        when(team.getId()).thenReturn(teamId);
        when(connection.getUser()).thenReturn(user);
        when(user.getId()).thenReturn(userId);
        when(connection.isActive()).thenReturn(true);
        when(connection.getProvider()).thenReturn(VcsProvider.GITHUB);
        when(connection.getRepoUrl()).thenReturn("https://github.com/Arnold1307/sdlc-plattform.git");
        when(connection.getAccessToken()).thenReturn("encrypted-token");
        when(encryptionService.decrypt("encrypted-token")).thenReturn("secret-token");
    }

    @Test
    void loadsAndValidatesTheVersionedCatalog() {
        when(github.readRegistry(anyString(), eq("main"), eq("secret-token"))).thenReturn(registryJson());

        HarnessCatalog catalog = service.getCatalog(teamId, connectionId, userId);

        assertEquals(1, catalog.schemaVersion());
        assertEquals("pruefstand", catalog.harnesses().getFirst().id());
        verify(github).readRegistry(
                eq("https://github.com/Arnold1307/sdlc-plattform"),
                eq("main"),
                eq("secret-token")
        );
    }

    @Test
    void createsAPullRequestForEditableMetadata() {
        when(github.readRegistry(anyString(), anyString(), anyString())).thenReturn(registryJson());
        when(github.createRegistryProposal(anyString(), anyString(), anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn("https://github.com/Arnold1307/sdlc-plattform/pull/42");
        HarnessDefinition updated = new HarnessDefinition(
                "pruefstand",
                "Prüfstand",
                "Aktualisierte Beschreibung",
                "Codequalität",
                "GitHub Composite Action",
                "https://github.com/Arnold1307/Pipeline",
                List.of(HarnessCapability.SECURITY_SCAN),
                List.of("Java"),
                List.of("SARIF-Bericht"),
                List.of()
        );
        HarnessCatalog proposed = new HarnessCatalog(1, List.of(updated));
        CreateHarnessProposalRequest request = new CreateHarnessProposalRequest(
                connectionId,
                proposed,
                "Harness-Profil aktualisieren",
                "Metadaten anpassen"
        );

        HarnessProposalResponse response = service.createProposal(teamId, userId, request);

        assertEquals("https://github.com/Arnold1307/sdlc-plattform/pull/42", response.pullRequestUrl());
        verify(github).createRegistryProposal(
                eq("https://github.com/Arnold1307/sdlc-plattform"),
                eq("main"),
                eq("secret-token"),
                startsWith("harness-update-"),
                eq("Harness-Profil aktualisieren"),
                eq("Metadaten anpassen"),
                contains("Aktualisierte Beschreibung")
        );
    }

    @Test
    void rejectsChangesToRunnerAndSourceBeforeCreatingABranch() throws Exception {
        when(github.readRegistry(anyString(), anyString(), anyString())).thenReturn(registryJson());
        HarnessDefinition original = new ObjectMapper().convertValue(
                new ObjectMapper().readTree(registryJson()).get("harnesses").get(0),
                HarnessDefinition.class
        );
        HarnessDefinition changedRunner = new HarnessDefinition(
                original.id(), original.name(), original.description(), original.category(),
                "arbitrary command", original.sourceUrl(), original.capabilities(), original.languages(),
                original.artifacts(), original.limitations()
        );
        CreateHarnessProposalRequest request = new CreateHarnessProposalRequest(
                connectionId,
                new HarnessCatalog(1, List.of(changedRunner)),
                "Unsafe change",
                "Should be rejected"
        );

        assertThrows(IllegalArgumentException.class, () -> service.createProposal(teamId, userId, request));
        verify(github, never()).createRegistryProposal(anyString(), anyString(), anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void loadsReadOnlyWorkflowHistoryFromTheHarnessRepository() {
        when(connection.getRepoUrl()).thenReturn("https://github.com/Arnold1307/Pipeline.git");
        List<GitHubWorkflowRun> runs = List.of(new GitHubWorkflowRun(
                21,
                "Prüfstand",
                "completed",
                "success",
                "pull_request",
                "main",
                "abcdef123456",
                "https://github.com/Arnold1307/Pipeline/actions/runs/21",
                "2026-12-17T10:00:00Z",
                125000L
        ));
        when(github.listWorkflowRuns(
                "https://github.com/Arnold1307/Pipeline",
                "pruefstand.yml",
                "secret-token"
        )).thenReturn(runs);

        assertEquals(runs, service.getRuns(teamId, "pruefstand", connectionId, userId));
        verify(github).listWorkflowRuns(
                "https://github.com/Arnold1307/Pipeline",
                "pruefstand.yml",
                "secret-token"
        );
    }

    @Test
    void rejectsUnknownHarnessRunHistoryAndWrongRepositoryConnections() {
        assertThrows(
                com.actor.shared.exception.ResourceNotFoundException.class,
                () -> service.getRuns(teamId, "unknown", connectionId, userId)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> service.getRuns(teamId, "pruefstand", connectionId, userId)
        );
        verify(github, never()).listWorkflowRuns(anyString(), anyString(), anyString());
    }

    @Test
    void loadsReadOnlyJobsAndStepsForAWorkflowRun() {
        when(connection.getRepoUrl()).thenReturn("https://github.com/Arnold1307/Pipeline.git");
        when(github.listWorkflowRuns(
                "https://github.com/Arnold1307/Pipeline",
                "pruefstand.yml",
                "secret-token"
        )).thenReturn(List.of(new GitHubWorkflowRun(
                42,
                "Prüfstand",
                "completed",
                "success",
                "push",
                "main",
                "abcdef123456",
                "https://github.com/Arnold1307/Pipeline/actions/runs/42",
                "2026-12-17T10:00:00Z",
                125000L
        )));
        List<GitHubWorkflowJob> jobs = List.of(new GitHubWorkflowJob(
                31,
                "unit-tests",
                "completed",
                "success",
                125000L,
                List.of(new GitHubWorkflowStep(1, "Run unit tests", "completed", "success", 120000L))
        ));
        when(github.listWorkflowRunJobs(
                "https://github.com/Arnold1307/Pipeline",
                42,
                "secret-token"
        )).thenReturn(jobs);

        assertEquals(jobs, service.getRunJobs(teamId, "pruefstand", 42, connectionId, userId));
        verify(github).listWorkflowRunJobs(
                "https://github.com/Arnold1307/Pipeline",
                42,
                "secret-token"
        );
    }

    @Test
    void rejectsNonPositiveWorkflowRunIds() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.getRunJobs(teamId, "pruefstand", 0, connectionId, userId)
        );
        verify(github, never()).listWorkflowRunJobs(anyString(), anyLong(), anyString());
    }

    @Test
    void refusesToReadJobsForARunOutsideTheHarnessHistory() {
        when(connection.getRepoUrl()).thenReturn("https://github.com/Arnold1307/Pipeline.git");
        when(github.listWorkflowRuns(anyString(), anyString(), anyString())).thenReturn(List.of());

        assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> service.getRunJobs(teamId, "pruefstand", 99, connectionId, userId)
        );
        verify(github, never()).listWorkflowRunJobs(anyString(), anyLong(), anyString());
    }

    private String registryJson() {
        return """
                {
                  "schemaVersion": 1,
                  "harnesses": [{
                    "id": "pruefstand",
                    "name": "Prüfstand",
                    "description": "Prüft Änderungen.",
                    "category": "Codequalität",
                    "runner": "GitHub Composite Action",
                    "sourceUrl": "https://github.com/Arnold1307/Pipeline",
                    "capabilities": ["CODE_REVIEW", "SECURITY_SCAN"],
                    "languages": ["Java"],
                    "artifacts": ["SARIF-Bericht"],
                    "limitations": []
                  }]
                }
                """;
    }
}
