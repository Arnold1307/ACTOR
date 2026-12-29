package com.actor.work.spec;

import com.actor.collaboration.document.Document;
import com.actor.collaboration.document.DocumentRepository;
import com.actor.collaboration.document.DocumentScope;
import com.actor.collaboration.document.DocumentSourceType;
import com.actor.identity.user.User;
import com.actor.identity.user.UserRepository;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import com.actor.work.agent.*;
import com.actor.work.backlog.Backlog;
import com.actor.work.backlog.BacklogRepository;
import com.actor.work.sprint.Sprint;
import com.actor.work.sprint.SprintRepository;
import com.actor.work.task.*;
import de.sdlc.contracts.factoryspec.FactorySpec;
import de.sdlc.contracts.factoryspec.FactorySpecParser;
import de.sdlc.contracts.factoryspec.TicketPlanItem;
import com.actor.work.spec.FactorySpecMapper.ImportedSpec;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class FactorySpecImportService {

    private static final Logger log = LoggerFactory.getLogger(FactorySpecImportService.class);

    private final BacklogRepository backlogRepository;
    private final SprintRepository sprintRepository;
    private final TaskRepository taskRepository;
    private final DocumentRepository documentRepository;
    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final AgentRepository agentRepository;
    private final TaskCommentRepository taskCommentRepository;
    private final TaskAgentResultService agentResultService;
    private final JdbcTemplate jdbcTemplate;
    private final EntityManager entityManager;

    public FactorySpecImportService(BacklogRepository backlogRepository,
                                    SprintRepository sprintRepository,
                                    TaskRepository taskRepository,
                                    DocumentRepository documentRepository,
                                    UserRepository userRepository,
                                    TeamRepository teamRepository,
                                    AgentRepository agentRepository,
                                    TaskCommentRepository taskCommentRepository,
                                    TaskAgentResultService agentResultService,
                                    JdbcTemplate jdbcTemplate,
                                    EntityManager entityManager) {
        this.backlogRepository = backlogRepository;
        this.sprintRepository = sprintRepository;
        this.taskRepository = taskRepository;
        this.documentRepository = documentRepository;
        this.userRepository = userRepository;
        this.teamRepository = teamRepository;
        this.agentRepository = agentRepository;
        this.taskCommentRepository = taskCommentRepository;
        this.agentResultService = agentResultService;
        this.jdbcTemplate = jdbcTemplate;
        this.entityManager = entityManager;
    }

    @Transactional
    public FactorySpecImportResponse importSpec(FactorySpecImportRequest request, UUID creatorUserId) {
        log.info("Importing factory-spec/v1 document...");
        // Prueft Pruefsumme, Format, Pflichtfelder und Kriterien; ein Entwurf wird mit NOT_APPROVED abgelehnt.
        FactorySpec parsed = FactorySpecParser.parse(request.markdown()).requireApproved();
        ImportedSpec spec = FactorySpecMapper.toImported(parsed, request.markdown());

        User creator = null;
        if (creatorUserId != null) {
            creator = userRepository.findById(creatorUserId).orElse(null);
        }

        Backlog backlog = resolveBacklog(request, creator);
        Team team = backlog.getTeam();

        // Serialize imports for the same team/checksum so concurrent retries cannot create duplicate tasks.
        String sourceSha = spec.checksum();
        jdbcTemplate.queryForObject("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))", Object.class,
                team.getId() + ":" + sourceSha);
        List<FactorySpecImportReceipt> priorReceipts = jdbcTemplate.query(
                "SELECT task_id, document_id, subtask_count FROM factory_spec_import_receipts WHERE team_id = ? AND source_sha256 = ?",
                (rs, rowNum) -> new FactorySpecImportReceipt(
                        rs.getObject("task_id", UUID.class), rs.getObject("document_id", UUID.class), rs.getInt("subtask_count")),
                team.getId(), sourceSha);
        if (priorReceipts != null && !priorReceipts.isEmpty()) {
            FactorySpecImportReceipt receipt = priorReceipts.get(0);
            Task existingTask = taskRepository.findById(receipt.taskId())
                    .orElseThrow(() -> new IllegalStateException("Import receipt references a missing task"));
            return new FactorySpecImportResponse(receipt.taskId(), receipt.documentId(), spec.ref(), spec.title(),
                    spec.acceptanceCriteria().size(), sourceSha, existingTask.getTitle(), existingTask.getPriority(),
                    existingTask.getColumn(), receipt.subtaskCount(), true);
        }

        // 1. Create and persist Document
        String docTitle = (spec.ref() != null && !spec.ref().isBlank())
                ? "[Spec] " + spec.ref() + " - " + spec.title()
                : "[Spec] " + spec.title();

        Document doc = new Document();
        doc.setTeam(team);
        if (creator != null) {
            doc.setCreatedBy(creator);
        }
        doc.setTitle(docTitle);
        doc.setContent(spec.rawMarkdown());
        doc.setSourceType(DocumentSourceType.TEXT);
        doc.setScope(DocumentScope.TEAM);
        doc.setUpdatedAt(Instant.now());
        Document savedDoc = documentRepository.save(doc);

        // 2. Build User Story Description
        String userStoryDescription = buildUserStoryDescription(spec);

        // 3. Create Task (User Story / Work Item)
        String taskTitle = (spec.ref() != null && !spec.ref().isBlank())
                ? "[" + spec.ref() + "] " + spec.title()
                : spec.title();

        Task task = new Task();
        task.setTitle(taskTitle);
        task.setDescription(userStoryDescription);
        task.setPriority(request.priority() != null ? request.priority() : TaskPriority.MEDIUM);
        task.setColumn(request.column() != null ? request.column() : TaskColumn.REQUIREMENT_ENGINEER);
        task.setBacklog(backlog);
        task.setDocument(savedDoc);

        if (request.sprintId() != null) {
            sprintRepository.findById(request.sprintId()).ifPresent(task::setSprint);
        }

        Task savedTask = taskRepository.save(task);

        if (creator != null) {
            savedTask.getWatchers().add(creator);
            taskRepository.save(savedTask);
        }

        int subtaskCount = createTicketPlanSubtasks(savedTask, backlog, request, parsed.ticketPlan());

        // 4. Pin Document in task_documents (flush so JDBC sees the just-saved rows)
        entityManager.flush();
        jdbcTemplate.update(
                "INSERT INTO task_documents (task_id, document_id) VALUES (?, ?) ON CONFLICT DO NOTHING",
                savedTask.getId(), savedDoc.getId()
        );

        // 5. Store parsed Acceptance Criteria in TaskAgentResult (REQUIREMENT_ENGINEER)
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("format", spec.format());
        metadata.put("ref", spec.ref());
        metadata.put("title", spec.title());
        metadata.put("checksum", spec.checksum());
        metadata.put("state", spec.state());
        metadata.put("version", spec.version());
        metadata.put("criteriaCount", spec.acceptanceCriteria().size());
        metadata.put("criteria", spec.acceptanceCriteria());
        metadata.put("subtaskCount", subtaskCount);

        StringBuilder akText = new StringBuilder();
        akText.append("### Akzeptanzkriterien für ").append(taskTitle).append("\n\n");
        for (FactorySpecCriterion c : spec.acceptanceCriteria()) {
            akText.append(c.formatted()).append("\n\n");
        }

        agentResultService.upsert(
                savedTask.getId(),
                AgentRole.REQUIREMENT_ENGINEER,
                AgentResultType.TEXT,
                akText.toString().trim(),
                agentResultService.toJson(metadata)
        );

        // 6. Add comment documenting spec import
        TaskComment comment = new TaskComment();
        comment.setTask(savedTask);
        comment.setAuthorType(CommentAuthorType.AGENT);
        agentRepository.findByRole(AgentRole.REQUIREMENT_ENGINEER).ifPresent(comment::setAgent);
        comment.setContent("📋 Factory-Spec (" + spec.format() + ") importiert. Ref: " + spec.ref() +
                ", Prüfsumme: " + spec.checksum() + " mit " + spec.acceptanceCriteria().size() +
                " Akzeptanzkriterien verknüpft.");
        taskCommentRepository.save(comment);

        jdbcTemplate.update("""
                INSERT INTO factory_spec_import_receipts (team_id, source_sha256, task_id, document_id, subtask_count)
                VALUES (?, ?, ?, ?, ?) ON CONFLICT (team_id, source_sha256) DO NOTHING
                """, team.getId(), sourceSha, savedTask.getId(), savedDoc.getId(), subtaskCount);

        log.info("Factory-Spec erfolgreich importiert: taskId={} documentId={} ref={} subtasks={}",
                savedTask.getId(), savedDoc.getId(), spec.ref(), subtaskCount);

        return new FactorySpecImportResponse(
                savedTask.getId(),
                savedDoc.getId(),
                spec.ref(),
                spec.title(),
                spec.acceptanceCriteria().size(),
                spec.checksum(),
                savedTask.getTitle(),
                savedTask.getPriority(),
                savedTask.getColumn(),
                subtaskCount,
                false
        );
    }

    private Backlog resolveBacklog(FactorySpecImportRequest request, User creator) {
        if (request.backlogId() != null) {
            return backlogRepository.findById(request.backlogId())
                    .orElseThrow(() -> new ResourceNotFoundException("Backlog not found: " + request.backlogId()));
        }
        if (request.teamId() != null) {
            return backlogRepository.findByTeamId(request.teamId())
                    .orElseGet(() -> {
                        Team team = teamRepository.findById(request.teamId())
                                .orElseThrow(() -> new ResourceNotFoundException("Team not found: " + request.teamId()));
                        Backlog b = new Backlog();
                        b.setTeam(team);
                        return backlogRepository.save(b);
                    });
        }
        if (request.sprintId() != null) {
            Sprint sprint = sprintRepository.findById(request.sprintId())
                    .orElseThrow(() -> new ResourceNotFoundException("Sprint not found: " + request.sprintId()));
            return backlogRepository.findByTeamId(sprint.getTeam().getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Backlog not found for sprint's team"));
        }
        if (creator != null) {
            var teams = teamRepository.findByMembersId(creator.getId());
            if (!teams.isEmpty()) {
                UUID teamId = teams.get(0).getId();
                return backlogRepository.findByTeamId(teamId)
                        .orElseThrow(() -> new ResourceNotFoundException("Backlog not found for team: " + teamId));
            }
        }
        // Fallback: first available backlog
        return backlogRepository.findAll().stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("No backlog found. Please provide teamId or backlogId."));
    }

    /**
     * Legt Kind-Aufgaben aus {@code ## Ticket-Plan} an. Blocker werden in der Beschreibung
     * als TP-IDs festgehalten; die Reihenfolge folgt der Datei ({@code position}).
     */
    private int createTicketPlanSubtasks(
            Task parent,
            Backlog backlog,
            FactorySpecImportRequest request,
            List<TicketPlanItem> plan
    ) {
        if (plan == null || plan.isEmpty()) {
            return 0;
        }
        int position = 0;
        for (TicketPlanItem item : plan) {
            Task child = new Task();
            child.setTitle(item.title());
            child.setDescription(buildTicketPlanDescription(item));
            child.setPriority(request.priority() != null ? request.priority() : TaskPriority.MEDIUM);
            child.setColumn(request.column() != null ? request.column() : TaskColumn.REQUIREMENT_ENGINEER);
            child.setBacklog(backlog);
            child.setParent(parent);
            child.setPosition(position++);
            if (request.sprintId() != null) {
                sprintRepository.findById(request.sprintId()).ifPresent(child::setSprint);
            }
            taskRepository.save(child);
        }
        return plan.size();
    }

    private static String buildTicketPlanDescription(TicketPlanItem item) {
        StringBuilder sb = new StringBuilder();
        sb.append("**Ticket-Plan:** `").append(item.id()).append("`\n");
        sb.append("**Requirement:** `").append(item.requirement()).append("`\n");
        sb.append("**Aktion:** ").append(item.action()).append("\n");
        if (!item.scenarios().isEmpty()) {
            sb.append("**Szenarien:** ").append(String.join(", ", item.scenarios())).append("\n");
        }
        if (!item.blockedBy().isEmpty()) {
            sb.append("**Blockiert durch:** ").append(String.join(", ", item.blockedBy())).append("\n");
        }
        if (item.ticket() != null && !item.ticket().isBlank()) {
            sb.append("**Ticket:** `").append(item.ticket()).append("`\n");
        }
        return sb.toString().trim();
    }

    private String buildUserStoryDescription(ImportedSpec spec) {
        StringBuilder sb = new StringBuilder();
        sb.append("## User Story\n\n");
        if (spec.ref() != null && !spec.ref().isBlank()) {
            sb.append("**Referenz:** `").append(spec.ref()).append("`  \n");
        }
        if (spec.state() != null && !spec.state().isBlank()) {
            sb.append("**Status:** ").append(spec.state()).append("  \n");
        }
        if (spec.checksum() != null && !spec.checksum().isBlank()) {
            sb.append("**Prüfsumme:** `").append(spec.checksum()).append("`  \n");
        }
        sb.append("\n");

        if (spec.goal() != null && !spec.goal().isBlank()) {
            sb.append("### Ziel\n").append(spec.goal()).append("\n\n");
        }

        if (spec.nonGoals() != null && !spec.nonGoals().isEmpty()) {
            sb.append("### Nicht-Ziele\n");
            for (String ng : spec.nonGoals()) {
                sb.append("- ").append(ng).append("\n");
            }
            sb.append("\n");
        }

        if (spec.acceptanceCriteria() != null && !spec.acceptanceCriteria().isEmpty()) {
            sb.append("### Akzeptanzkriterien\n");
            for (FactorySpecCriterion ak : spec.acceptanceCriteria()) {
                sb.append(ak.formatted()).append("\n\n");
            }
        }

        if (spec.background() != null && !spec.background().isBlank()) {
            sb.append("### Hintergrund\n").append(spec.background()).append("\n");
        }

        return sb.toString().trim();
    }
}
