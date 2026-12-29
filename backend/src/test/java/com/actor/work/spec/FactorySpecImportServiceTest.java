package com.actor.work.spec;

import com.actor.collaboration.document.Document;
import com.actor.collaboration.document.DocumentRepository;
import com.actor.identity.user.User;
import com.actor.identity.user.UserRepository;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import com.actor.work.agent.Agent;
import com.actor.work.agent.AgentRepository;
import com.actor.work.agent.AgentRole;
import com.actor.work.agent.TaskAgentResultService;
import com.actor.work.backlog.Backlog;
import com.actor.work.backlog.BacklogRepository;
import com.actor.work.sprint.SprintRepository;
import com.actor.work.task.*;
import de.sdlc.contracts.factoryspec.Checksums;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import jakarta.persistence.EntityManager;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FactorySpecImportServiceTest {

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
    @Mock private EntityManager entityManager;

    private FactorySpecImportService service;

    private Team team;
    private Backlog backlog;
    private User user;
    private UUID teamId;
    private UUID userId;

    @BeforeEach
    void setUp() {
        service = new FactorySpecImportService(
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

        teamId = UUID.randomUUID();
        userId = UUID.randomUUID();

        team = new Team();
        team.setId(teamId);
        team.setName("Engineering");

        backlog = new Backlog();
        backlog.setId(UUID.randomUUID());
        backlog.setTeam(team);

        user = new User();
        user.setId(userId);
        user.setUsername("developer");
    }

    /** Setzt die Pruefsumme wie factory-spec/v1 sie verlangt: SHA-256 ueber den Koerper, ohne die checksum-Zeile. */
    private static String signed(String markdown) {
        return markdown.replaceFirst("(?m)^checksum:.*$", "checksum: " + Checksums.bodyChecksum(markdown));
    }

    @Test
    @DisplayName("Import factory-spec/v1 creates Document, Task, AgentResult and Comment")
    void importSpec_createsAllEntities() {
        String specMarkdown = signed("""
                ---
                format: factory-spec/v1
                ref: 'SPEC-77'
                title: 'Retry Pipeline'
                version: 1
                state: approved
                checksum: 'sha256:abc12345'
                ---

                ## Ziel
                Failed builds retry once automatically.

                ## Nicht-Ziele
                - Endless loops

                ## Akzeptanzkriterien
                ### AK-1
                - **Gegeben** ein Build schlägt fehl
                - **Wenn** der Fehler transient ist
                - **Dann** wird der Build genau einmal wiederholt

                ## Hintergrund
                Reduziert manuelle Eingriffe.
                """);

        FactorySpecImportRequest req = new FactorySpecImportRequest(
                teamId, null, null, specMarkdown, TaskPriority.HIGH, TaskColumn.REQUIREMENT_ENGINEER
        );

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(backlogRepository.findByTeamId(teamId)).thenReturn(Optional.of(backlog));

        when(documentRepository.save(any(Document.class))).thenAnswer(inv -> {
            Document d = inv.getArgument(0);
            d.setId(UUID.randomUUID());
            return d;
        });

        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
            Task t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(UUID.randomUUID());
            }
            return t;
        });

        Agent reAgent = new Agent();
        reAgent.setRole(AgentRole.REQUIREMENT_ENGINEER);
        when(agentRepository.findByRole(AgentRole.REQUIREMENT_ENGINEER)).thenReturn(Optional.of(reAgent));

        FactorySpecImportResponse response = service.importSpec(req, userId);

        assertThat(response).isNotNull();
        assertThat(response.ref()).isEqualTo("SPEC-77");
        assertThat(response.title()).isEqualTo("Retry Pipeline");
        assertThat(response.taskTitle()).isEqualTo("[SPEC-77] Retry Pipeline");
        assertThat(response.criteriaCount()).isEqualTo(1);
        assertThat(response.checksum()).isEqualTo(Checksums.bodyChecksum(specMarkdown));
        assertThat(response.priority()).isEqualTo(TaskPriority.HIGH);

        // Verify Document saved
        ArgumentCaptor<Document> docCaptor = ArgumentCaptor.forClass(Document.class);
        verify(documentRepository).save(docCaptor.capture());
        Document capturedDoc = docCaptor.getValue();
        assertThat(capturedDoc.getTitle()).contains("SPEC-77");
        assertThat(capturedDoc.getContent()).isEqualTo(specMarkdown);
        assertThat(capturedDoc.getTeam()).isEqualTo(team);

        // Verify Task saved
        ArgumentCaptor<Task> taskCaptor = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository, atLeastOnce()).save(taskCaptor.capture());
        Task capturedTask = taskCaptor.getValue();
        assertThat(capturedTask.getTitle()).isEqualTo("[SPEC-77] Retry Pipeline");
        assertThat(capturedTask.getDescription()).contains("Failed builds retry once automatically");
        assertThat(capturedTask.getDescription()).contains("AK-1");
        assertThat(capturedTask.getDocument()).isNotNull();
        assertThat(capturedTask.getBacklog()).isEqualTo(backlog);

        assertThat(response.subtaskCount()).isZero();

        // Verify Acceptance Criteria saved in TaskAgentResult
        verify(agentResultService).upsert(
                eq(capturedTask.getId()),
                eq(AgentRole.REQUIREMENT_ENGINEER),
                eq(com.actor.work.agent.AgentResultType.TEXT),
                contains("AK-1"),
                any()
        );

        // Verify TaskComment saved
        ArgumentCaptor<TaskComment> commentCaptor = ArgumentCaptor.forClass(TaskComment.class);
        verify(taskCommentRepository).save(commentCaptor.capture());
        assertThat(commentCaptor.getValue().getContent()).contains("Factory-Spec");
        assertThat(commentCaptor.getValue().getContent()).contains("SPEC-77");
    }

    @Test
    @DisplayName("Same team and checksum returns the existing receipt without creating another import")
    @SuppressWarnings({"unchecked", "rawtypes"})
    void importSpec_duplicateReturnsExistingReceipt() {
        String markdown = signed("---\nformat: factory-spec/v1\nref: 'RCPT-1'\ntitle: Receipt\nversion: 1\nstate: approved\nchecksum: sha256:stable\n---\n\n## Ziel\nImport once.\n\n## Akzeptanzkriterien\n### AK-1\n- **Gegeben** ein Import\n- **Wenn** er wiederholt wird\n- **Dann** entsteht keine zweite Aufgabe");
        FactorySpecImportRequest request = new FactorySpecImportRequest(
                teamId, null, null, markdown, TaskPriority.MEDIUM, TaskColumn.REQUIREMENT_ENGINEER);
        UUID existingTaskId = UUID.randomUUID();
        UUID existingDocumentId = UUID.randomUUID();
        Task existingTask = new Task();
        existingTask.setId(existingTaskId);
        existingTask.setTitle("Existing receipt task");
        existingTask.setPriority(TaskPriority.HIGH);
        existingTask.setColumn(TaskColumn.REQUIREMENT_ENGINEER);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(backlogRepository.findByTeamId(teamId)).thenReturn(Optional.of(backlog));
        when(jdbcTemplate.query(any(String.class), any(org.springframework.jdbc.core.RowMapper.class),
                eq(teamId), eq(Checksums.bodyChecksum(markdown))))
                .thenReturn(List.of(new FactorySpecImportReceipt(existingTaskId, existingDocumentId, 2)));
        when(taskRepository.findById(existingTaskId)).thenReturn(Optional.of(existingTask));

        FactorySpecImportResponse response = service.importSpec(request, userId);

        assertThat(response.duplicate()).isTrue();
        assertThat(response.taskId()).isEqualTo(existingTaskId);
        assertThat(response.documentId()).isEqualTo(existingDocumentId);
        assertThat(response.subtaskCount()).isEqualTo(2);
        verify(documentRepository, never()).save(any(Document.class));
        verify(taskRepository, never()).save(any(Task.class));
        verify(jdbcTemplate, never()).update(contains("INSERT INTO factory_spec_import_receipts"), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Ticket-Plan creates child tasks with parent_id and blocked_by")
    void importSpec_createsTicketPlanSubtasks() {
        String specMarkdown = signed("""
                ---
                format: factory-spec/v1
                ref: 'SPEC-17'
                title: 'Passwort-Reset'
                version: 2
                state: approved
                checksum: 'sha256:abc'
                ---

                ## Ziel
                Nutzer können ihr Passwort zurücksetzen.

                ## Akzeptanzkriterien
                ### AK-1
                - **Gegeben** ein Nutzer
                - **Wenn** er Reset anfordert
                - **Dann** erhält er einen Link

                ### AK-2
                - **Gegeben** ein abgelaufener Link
                - **Wenn** er geöffnet wird
                - **Dann** erscheint eine Fehlermeldung

                ## Ticket-Plan
                ### TP-1
                - **Titel** Reset-Link senden
                - **Requirement** REQ-1
                - **Aktion** create
                - **Szenarien** AK-1, AK-2
                - **Blockiert durch**
                - **Ticket**

                ### TP-2
                - **Titel** Abgelaufenen Link prüfen
                - **Requirement** REQ-1
                - **Aktion** create
                - **Szenarien** AK-2
                - **Blockiert durch** TP-1
                - **Ticket** OPS-40
                """);

        FactorySpecImportRequest req = new FactorySpecImportRequest(
                teamId, null, null, specMarkdown, TaskPriority.MEDIUM, TaskColumn.REQUIREMENT_ENGINEER
        );

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(backlogRepository.findByTeamId(teamId)).thenReturn(Optional.of(backlog));
        when(documentRepository.save(any(Document.class))).thenAnswer(inv -> {
            Document d = inv.getArgument(0);
            d.setId(UUID.randomUUID());
            return d;
        });
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
            Task t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(UUID.randomUUID());
            }
            return t;
        });
        Agent reAgent = new Agent();
        reAgent.setRole(AgentRole.REQUIREMENT_ENGINEER);
        when(agentRepository.findByRole(AgentRole.REQUIREMENT_ENGINEER)).thenReturn(Optional.of(reAgent));

        FactorySpecImportResponse response = service.importSpec(req, userId);

        assertThat(response.subtaskCount()).isEqualTo(2);
        ArgumentCaptor<Task> taskCaptor = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository, atLeast(3)).save(taskCaptor.capture());
        List<Task> saved = taskCaptor.getAllValues();
        Task parent = saved.stream().filter(t -> t.getParent() == null).findFirst().orElseThrow();
        List<Task> children = saved.stream().filter(t -> t.getParent() != null).toList();
        assertThat(children).hasSize(2);
        assertThat(children.get(0).getParent()).isSameAs(parent);
        assertThat(children.get(0).getTitle()).isEqualTo("Reset-Link senden");
        assertThat(children.get(1).getTitle()).isEqualTo("Abgelaufenen Link prüfen");
        assertThat(children.get(1).getDescription()).contains("Blockiert durch").contains("TP-1");
        assertThat(children.get(1).getPosition()).isEqualTo(1);
        verify(jdbcTemplate).update(
                contains("INSERT INTO factory_spec_import_receipts"),
                eq(teamId),
                any(),
                any(),
                any(),
                eq(2)
        );
    }

    @Test
    @DisplayName("Declared factory-spec checksum is the import receipt key")
    void importSpec_declaredChecksumIsImportReceiptKey() {
        String specMarkdown = signed("""
                ---
                format: factory-spec/v1
                ref: PAY-3
                title: Zahlung
                version: 1
                state: approved
                checksum: sha256:0000
                ---

                ## Ziel
                Zahlung erfassen.

                ## Akzeptanzkriterien
                ### AK-1
                - **Gegeben** ein Warenkorb
                - **Wenn** bezahlt wird
                - **Dann** existiert ein Beleg
                """);
        String declaredChecksum = Checksums.bodyChecksum(specMarkdown);

        FactorySpecImportRequest req = new FactorySpecImportRequest(
                teamId, null, null, specMarkdown, TaskPriority.HIGH, TaskColumn.REQUIREMENT_ENGINEER
        );

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(backlogRepository.findByTeamId(teamId)).thenReturn(Optional.of(backlog));

        when(documentRepository.save(any(Document.class))).thenAnswer(inv -> {
            Document d = inv.getArgument(0);
            d.setId(UUID.randomUUID());
            return d;
        });

        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
            Task t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(UUID.randomUUID());
            }
            return t;
        });

        Agent reAgent = new Agent();
        reAgent.setRole(AgentRole.REQUIREMENT_ENGINEER);
        when(agentRepository.findByRole(AgentRole.REQUIREMENT_ENGINEER)).thenReturn(Optional.of(reAgent));

        FactorySpecImportResponse response = service.importSpec(req, userId);

        assertThat(response.checksum()).isEqualTo(declaredChecksum);

        verify(jdbcTemplate).update(
                contains("INSERT INTO factory_spec_import_receipts"),
                eq(teamId),
                eq(declaredChecksum),
                any(),
                any(),
                eq(0)
        );

        ArgumentCaptor<Task> taskCaptor = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository, atLeastOnce()).save(taskCaptor.capture());
        Task capturedTask = taskCaptor.getAllValues().stream()
                .filter(t -> "[PAY-3] Zahlung".equals(t.getTitle()))
                .findFirst()
                .orElseThrow();
        assertThat(capturedTask.getDescription()).contains(declaredChecksum);
    }
}
