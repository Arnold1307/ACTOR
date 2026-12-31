package com.actor.work.spec;

import com.actor.collaboration.document.Document;
import com.actor.collaboration.document.DocumentRepository;
import com.actor.team.Team;
import com.actor.work.agent.TaskAgentResultService;
import com.actor.work.backlog.Backlog;
import com.actor.work.backlog.BacklogRepository;
import com.actor.work.review.ReviewFeedbackController;
import com.actor.work.sprint.SprintRepository;
import com.actor.work.task.Task;
import com.actor.work.task.TaskCommentRepository;
import com.actor.work.task.TaskRepository;
import com.actor.identity.user.UserRepository;
import com.actor.team.TeamRepository;
import com.actor.work.agent.AgentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vertrags-Tests fuer den factory-spec-Import gegen die gemeinsamen Konformitaetsdateien
 * aus {@code sdlc-contracts/fixtures/factory-spec}. Die Fixtures werden direkt gelesen,
 * nicht kopiert. Der Pfad laesst sich mit {@code -Dsdlc.contracts.fixtures=...} ueberschreiben.
 * Sie laufen nur mit dem Maven-Profil {@code contracts}, weil die Fixtures in einem eigenen Repo
 * liegen. Fehlt das Verzeichnis trotz aktivem Profil, schlagen die Tests fehl (kein stilles Ueberspringen).
 *
 * Der Service laeuft mit echtem Parser und echtem Controller, die Repositories sind Mocks.
 * Dadurch sind keine Datenbank und kein Docker noetig.
 */
@Tag("contracts")
@ExtendWith(MockitoExtension.class)
class FactorySpecImportContractTest {

    private static final String HANDOFF_TOKEN = "contract-test-token";
    private static final Path FIXTURES = Path.of(
            System.getProperty("sdlc.contracts.fixtures", "../../sdlc-contracts/fixtures/factory-spec"));

    @Mock private BacklogRepository backlogRepository;
    @Mock private SprintRepository sprintRepository;
    @Mock private TaskRepository taskRepository;
    @Mock private DocumentRepository documentRepository;
    @Mock private UserRepository userRepository;
    @Mock private TeamRepository teamRepository;
    @Mock private AgentRepository agentRepository;
    @Mock private TaskCommentRepository taskCommentRepository;
    @Mock private TaskAgentResultService agentResultService;
    @Mock private JdbcTemplate jdbcTemplate;
    @Mock private jakarta.persistence.EntityManager entityManager;

    private FactorySpecImportService importService;
    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private UUID teamId;

    @BeforeEach
    void setUp() {
        importService = new FactorySpecImportService(
                backlogRepository,
                sprintRepository,
                taskRepository,
                documentRepository,
                userRepository,
                teamRepository,
                agentRepository,
                taskCommentRepository,
                agentResultService,
                jdbcTemplate,
                entityManager
        );
        mockMvc = MockMvcBuilders.standaloneSetup(new FactorySpecController(importService, HANDOFF_TOKEN)).build();
        objectMapper = new ObjectMapper();
        teamId = UUID.randomUUID();
        Backlog backlog = new Backlog();
        backlog.setId(UUID.randomUUID());
        Team team = new Team();
        team.setId(teamId);
        backlog.setTeam(team);
        // lenient: bei abgelehnten Imports wird das Backlog nie gelesen.
        lenient().when(backlogRepository.findByTeamId(teamId)).thenReturn(Optional.of(backlog));
        lenient().when(documentRepository.save(any(Document.class))).thenAnswer(inv -> {
            Document d = inv.getArgument(0);
            d.setId(UUID.randomUUID());
            return d;
        });
        lenient().when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
            Task t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(UUID.randomUUID());
            }
            return t;
        });
    }

    @Test
    @DisplayName("Import ohne Prüfsumme wird mit MISSING_CHECKSUM abgelehnt und legt nichts an")
    void importWithoutChecksumIsRejected() throws Exception {
        String markdown = fixture("invalid/no-checksum.md");

        mockMvc.perform(post("/api/v1/teams/" + teamId + "/specs/import")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(markdown)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MISSING_CHECKSUM"))
                .andExpect(jsonPath("$.message").isString());

        verify(documentRepository, never()).save(any(Document.class));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    @DisplayName("Import eines Entwurfs wird mit NOT_APPROVED abgelehnt")
    void importOfDraftIsRejected() throws Exception {
        String markdown = fixture("valid/draft-state.md");

        mockMvc.perform(post("/api/v1/teams/" + teamId + "/specs/import")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(markdown)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("NOT_APPROVED"));

        verify(documentRepository, never()).save(any(Document.class));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    @DisplayName("SpecLab-Export wird importiert und die Kriterien-IDs bleiben erhalten")
    void importOfSpeclabExportCreatesTasks() throws Exception {
        String markdown = fixture("valid/speclab-export-full.md");

        mockMvc.perform(post("/api/v1/teams/" + teamId + "/specs/import")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(markdown)))
                .andExpect(status().is2xxSuccessful())
                .andExpect(jsonPath("$.ref").value("SPEC-21"))
                .andExpect(jsonPath("$.criteriaCount").value(3));

        ArgumentCaptor<String> akText = ArgumentCaptor.forClass(String.class);
        verify(agentResultService).upsert(any(), any(), any(), akText.capture(), any());
        assertThat(akText.getValue())
                .contains("### AK-1")
                .contains("### AK-2")
                .contains("### AK-3");
    }

    private String fixture(String relativePath) throws IOException {
        return Files.readString(FIXTURES.resolve(relativePath), StandardCharsets.UTF_8);
    }

    private String requestBody(String markdown) throws Exception {
        return objectMapper.writeValueAsString(new FactorySpecImportRequest(
                teamId, null, null, markdown, null, null));
    }
}
