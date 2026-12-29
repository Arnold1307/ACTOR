package com.actor.integration.harness;

import com.actor.identity.user.User;
import com.actor.integration.vcs.GitHubWorkflowJob;
import com.actor.integration.vcs.GitHubWorkflowRun;
import com.actor.integration.vcs.VcsConnection;
import com.actor.integration.vcs.VcsConnectionRepository;
import com.actor.integration.vcs.VcsProvider;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.exception.UnauthorizedException;
import com.actor.shared.service.EncryptionService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class HarnessCatalogService {
    private static final String REGISTRY_REPOSITORY = "https://github.com/Arnold1307/sdlc-plattform";
    private static final String REGISTRY_BRANCH = "main";
    private static final Pattern HARNESS_ID = Pattern.compile("[a-z0-9][a-z0-9-]{0,79}");
    private static final Map<String, RunnerWorkflow> RUNNER_WORKFLOWS = Map.of(
            "pruefstand", new RunnerWorkflow("https://github.com/Arnold1307/Pipeline", "pruefstand.yml"),
            "golden-path", new RunnerWorkflow("https://github.com/Arnold1307/sdlc-plattform", "golden-path.yml")
    );

    private final VcsConnectionRepository connections;
    private final EncryptionService encryptionService;
    private final HarnessGitHubGateway github;
    private final ObjectMapper objectMapper;

    @Value("${actor.harness.registry.repository-url:" + REGISTRY_REPOSITORY + "}")
    private String registryRepository = REGISTRY_REPOSITORY;

    public HarnessCatalogService(
            VcsConnectionRepository connections,
            EncryptionService encryptionService,
            HarnessGitHubGateway github,
            ObjectMapper objectMapper
    ) {
        this.connections = connections;
        this.encryptionService = encryptionService;
        this.github = github;
        this.objectMapper = objectMapper;
    }

    public HarnessCatalog getCatalog(UUID teamId, UUID connectionId, UUID userId) {
        VcsConnection connection = getAuthorizedConnection(teamId, connectionId, userId);
        return parseCatalog(readRegistry(connection));
    }

    public List<GitHubWorkflowRun> getRuns(UUID teamId, String harnessId, UUID connectionId, UUID userId) {
        RunnerWorkflow workflow = RUNNER_WORKFLOWS.get(harnessId);
        if (workflow == null) {
            throw new ResourceNotFoundException("Für diesen Harness ist keine Laufhistorie angebunden.");
        }
        VcsConnection connection = getAuthorizedConnection(
                teamId,
                connectionId,
                userId,
                workflow.repositoryUrl()
        );
        try {
            return github.listWorkflowRuns(
                    workflow.repositoryUrl(),
                    workflow.workflowFile(),
                    encryptionService.decrypt(connection.getAccessToken())
            );
        } catch (RuntimeException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Die Laufhistorie konnte bei GitHub nicht gelesen werden. Prüfe, ob die Verbindung Actions-Läufe lesen darf.",
                    e
            );
        }
    }

    public List<GitHubWorkflowJob> getRunJobs(
            UUID teamId,
            String harnessId,
            long runId,
            UUID connectionId,
            UUID userId
    ) {
        RunnerWorkflow workflow = RUNNER_WORKFLOWS.get(harnessId);
        if (workflow == null) {
            throw new ResourceNotFoundException("Für diesen Harness sind keine Laufdetails angebunden.");
        }
        if (runId <= 0) {
            throw new IllegalArgumentException("Die Lauf-ID muss positiv sein.");
        }
        VcsConnection connection = getAuthorizedConnection(
                teamId,
                connectionId,
                userId,
                workflow.repositoryUrl()
        );
        try {
            String token = encryptionService.decrypt(connection.getAccessToken());
            boolean belongsToHarness = github.listWorkflowRuns(
                            workflow.repositoryUrl(),
                            workflow.workflowFile(),
                            token
                    ).stream()
                    .anyMatch(run -> run.id() == runId);
            if (!belongsToHarness) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Der Lauf gehört nicht zu diesem Harness oder ist nicht mehr in der aktuellen Historie.");
            }
            return github.listWorkflowRunJobs(
                    workflow.repositoryUrl(),
                    runId,
                    token
            );
        } catch (ResponseStatusException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Die Laufdetails konnten bei GitHub nicht gelesen werden. Prüfe, ob die Verbindung Actions-Läufe lesen darf.",
                    e
            );
        }
    }

    public HarnessProposalResponse createProposal(
            UUID teamId,
            UUID userId,
            CreateHarnessProposalRequest request
    ) {
        VcsConnection connection = getAuthorizedConnection(teamId, request.connectionId(), userId);
        HarnessCatalog current = readCatalog(connection);
        validateEditableChanges(current, request.catalog());

        String branch = "harness-update-" + UUID.randomUUID().toString().substring(0, 8);
        String json;
        try {
            json = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(request.catalog()) + "\n";
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Der Harness-Katalog konnte nicht serialisiert werden.", e);
        }
        try {
            String pullRequestUrl = github.createRegistryProposal(
                    registryRepository,
                    REGISTRY_BRANCH,
                    encryptionService.decrypt(connection.getAccessToken()),
                    branch,
                    request.title().trim(),
                    request.description().trim(),
                    json
            );
            if (pullRequestUrl == null || pullRequestUrl.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "GitHub hat keinen Pull Request zurückgegeben.");
            }
            return new HarnessProposalResponse(pullRequestUrl);
        } catch (ResponseStatusException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Der Pull Request konnte bei GitHub nicht erstellt werden.", e);
        }
    }

    private HarnessCatalog readCatalog(VcsConnection connection) {
        return parseCatalog(readRegistry(connection));
    }

    private String readRegistry(VcsConnection connection) {
        String content;
        try {
            content = github.readRegistry(
                    registryRepository,
                    REGISTRY_BRANCH,
                    encryptionService.decrypt(connection.getAccessToken())
            );
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Der Harness-Katalog konnte bei GitHub nicht gelesen werden.", e);
        }
        if (content == null || content.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Der Harness-Katalog fehlt im konfigurierten Repository.");
        }
        return content;
    }

    private HarnessCatalog parseCatalog(String content) {
        try {
            HarnessCatalog catalog = objectMapper.readValue(content, HarnessCatalog.class);
            validateCatalog(catalog);
            return catalog;
        } catch (JsonProcessingException | IllegalArgumentException e) {
            throw new IllegalStateException("Der Harness-Katalog im Repository ist ungültig.", e);
        }
    }

    private VcsConnection getAuthorizedConnection(UUID teamId, UUID connectionId, UUID userId) {
        return getAuthorizedConnection(teamId, connectionId, userId, registryRepository);
    }

    private VcsConnection getAuthorizedConnection(
            UUID teamId,
            UUID connectionId,
            UUID userId,
            String expectedRepository
    ) {
        VcsConnection connection = connections.findById(connectionId)
                .orElseThrow(() -> new ResourceNotFoundException("GitHub-Verbindung nicht gefunden."));
        User owner = connection.getUser();
        if (!connection.getTeam().getId().equals(teamId)
                || owner == null
                || !owner.getId().equals(userId)) {
            throw new UnauthorizedException("Die GitHub-Verbindung gehört nicht zu diesem Team oder Benutzer.");
        }
        if (!connection.isActive() || connection.getProvider() != VcsProvider.GITHUB) {
            throw new IllegalArgumentException("Für den Harness-Katalog wird eine aktive GitHub-Verbindung benötigt.");
        }
        if (!normalizeRepository(connection.getRepoUrl()).equals(normalizeRepository(expectedRepository))) {
            throw new IllegalArgumentException(
                    "Die ausgewählte GitHub-Verbindung muss auf " + expectedRepository + " zeigen."
            );
        }
        return connection;
    }

    private void validateCatalog(HarnessCatalog catalog) {
        if (catalog == null || catalog.schemaVersion() != 1 || catalog.harnesses().isEmpty()) {
            throw new IllegalArgumentException("Der Harness-Katalog muss schemaVersion 1 und mindestens einen Eintrag enthalten.");
        }
        HashSet<String> ids = new HashSet<>();
        for (HarnessDefinition harness : catalog.harnesses()) {
            if (harness == null || harness.id() == null || !HARNESS_ID.matcher(harness.id()).matches()) {
                throw new IllegalArgumentException("Jeder Harness benötigt eine gültige, stabile ID.");
            }
            if (!ids.add(harness.id())) {
                throw new IllegalArgumentException("Harness-IDs müssen eindeutig sein: " + harness.id());
            }
            if (new HashSet<>(harness.capabilities()).size() != harness.capabilities().size()
                    || new HashSet<>(harness.languages()).size() != harness.languages().size()
                    || new HashSet<>(harness.artifacts()).size() != harness.artifacts().size()
                    || new HashSet<>(harness.limitations()).size() != harness.limitations().size()) {
                throw new IllegalArgumentException("Fähigkeiten, Sprachen und Nachweise dürfen keine Duplikate enthalten.");
            }
        }
    }

    private void validateEditableChanges(HarnessCatalog current, HarnessCatalog proposed) {
        validateCatalog(proposed);
        if (proposed.schemaVersion() != current.schemaVersion()) {
            throw new IllegalArgumentException("Die Schema-Version kann nicht über den Hub geändert werden.");
        }
        Map<String, HarnessDefinition> existingById = new HashMap<>();
        current.harnesses().forEach(harness -> existingById.put(harness.id(), harness));
        if (!existingById.keySet().equals(proposed.harnesses().stream().map(HarnessDefinition::id)
                .collect(java.util.stream.Collectors.toSet()))) {
            throw new IllegalArgumentException("Der Hub kann derzeit keine Harnesses hinzufügen oder entfernen.");
        }
        for (HarnessDefinition proposedHarness : proposed.harnesses()) {
            HarnessDefinition existing = existingById.get(proposedHarness.id());
            if (!existing.runner().equals(proposedHarness.runner())
                    || !existing.sourceUrl().equals(proposedHarness.sourceUrl())) {
                throw new IllegalArgumentException("Runner und Quellpfad sind schreibgeschützt.");
            }
        }
    }

    private String normalizeRepository(String url) {
        if (url == null) return "";
        return url.replaceAll("\\.git$", "").replaceAll("/+$", "").toLowerCase();
    }

    private record RunnerWorkflow(String repositoryUrl, String workflowFile) {}
}
