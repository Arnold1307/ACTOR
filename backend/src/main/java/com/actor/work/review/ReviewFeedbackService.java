package com.actor.work.review;

import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.team.Team;
import com.actor.work.agent.*;
import com.actor.work.events.SdlcEventOutbox;
import com.actor.work.task.*;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class ReviewFeedbackService {

    private static final Logger log = LoggerFactory.getLogger(ReviewFeedbackService.class);
    private static final Pattern HANDOFF_ID = Pattern.compile("^[a-f0-9]{64}$");
    // Gleiches Muster wie source.merge_commit in agent-handoff.schema.json (sdlc-contracts)
    private static final Pattern MERGE_COMMIT = Pattern.compile("[0-9a-f]{7,64}");
    private static final Set<String> SEVERITIES = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");
    private static final String LOCK_SQL = "SELECT pg_advisory_xact_lock(hashtextextended(?, 0))";

    private final TaskRepository taskRepository;
    private final TaskCommentRepository taskCommentRepository;
    private final TaskAgentResultService agentResultService;
    private final AgentRepository agentRepository;
    private final AgentNotificationRepository agentNotificationRepository;
    private final JdbcTemplate jdbcTemplate;
    private final EntityManager entityManager;
    private final SdlcEventOutbox eventOutbox;

    public ReviewFeedbackService(TaskRepository taskRepository,
                                 TaskCommentRepository taskCommentRepository,
                                 TaskAgentResultService agentResultService,
                                 AgentRepository agentRepository,
                                 AgentNotificationRepository agentNotificationRepository,
                                 JdbcTemplate jdbcTemplate,
                                 EntityManager entityManager) {
        this(taskRepository, taskCommentRepository, agentResultService, agentRepository,
                agentNotificationRepository, jdbcTemplate, entityManager, null);
    }

    @Autowired
    public ReviewFeedbackService(TaskRepository taskRepository,
                                 TaskCommentRepository taskCommentRepository,
                                 TaskAgentResultService agentResultService,
                                 AgentRepository agentRepository,
                                 AgentNotificationRepository agentNotificationRepository,
                                 JdbcTemplate jdbcTemplate,
                                 EntityManager entityManager,
                                 SdlcEventOutbox eventOutbox) {
        this.taskRepository = taskRepository;
        this.taskCommentRepository = taskCommentRepository;
        this.agentResultService = agentResultService;
        this.agentRepository = agentRepository;
        this.agentNotificationRepository = agentNotificationRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.entityManager = entityManager;
        this.eventOutbox = eventOutbox;
    }

    @Transactional
    public ReviewFeedbackResultDto processReviewFeedback(UUID explicitTaskId, AgentHandoffDto handoff) {
        if (handoff == null) {
            throw new IllegalArgumentException("Handoff fehlt.");
        }
        validateMergeCommit(handoff);
        String key = resolveIdempotencyKey(explicitTaskId, handoff);
        try {
            jdbcTemplate.queryForObject(LOCK_SQL, Object.class, "handoff:" + key);
            Optional<AgentHandoffReceipt> existing = findReceipt(key);
            if (existing.isPresent()) {
                log.info("Duplicate agent handoff for taskId={}", existing.get().taskId());
                return acceptedFrom(existing.get(), true, List.of());
            }

            UUID taskId = resolveTaskId(explicitTaskId, handoff);
            List<ReviewFindingDto> incoming = handoff.allFindings();
            FindingSplit split = splitFindings(incoming);
            if (!incoming.isEmpty() && split.accepted().isEmpty()) {
                throw new ReviewFindingsRejectedException(split.rejected());
            }

            Task task = taskRepository.findById(taskId)
                    .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + taskId));
            return storeNew(task, handoff, key, split);
        } catch (ReviewFindingsRejectedException | ResourceNotFoundException ex) {
            throw ex;
        } catch (TransientDataAccessException | DataAccessResourceFailureException ex) {
            log.warn("Agent-Handoff vor Quittung fehlgeschlagen ({})", ex.getClass().getSimpleName());
            throw new ReviewHandoffRetryableException("Empfang vorübergehend nicht möglich.", ex);
        }
    }

    private static void validateMergeCommit(AgentHandoffDto handoff) {
        String mergeCommit = handoff.source() == null ? null : handoff.source().mergeCommit();
        if (mergeCommit != null && !MERGE_COMMIT.matcher(mergeCommit).matches()) {
            throw new IllegalArgumentException(
                    "source.merge_commit muss 7 bis 64 Kleinbuchstaben-Hex-Zeichen sein.");
        }
    }

    private ReviewFeedbackResultDto storeNew(Task task, AgentHandoffDto handoff, String key, FindingSplit split) {
        List<ReviewFindingDto> accepted = split.accepted();
        log.info("Processing review feedback for taskId={} with {} accepted findings ({} rejected)",
                task.getId(), accepted.size(), split.rejected().size());

        String markdown = formatFeedbackMarkdown(handoff, accepted);
        AgentHandoffDto persisted = acceptedPayload(handoff, accepted);

        TaskComment comment = new TaskComment();
        comment.setTask(task);
        comment.setAuthorType(CommentAuthorType.AGENT);
        agentRepository.findByRole(AgentRole.CODE_REVIEWER).ifPresent(comment::setAgent);
        comment.setContent(markdown);
        TaskComment savedComment = taskCommentRepository.save(comment);

        TaskAgentResult agentResult = agentResultService.upsert(
                task.getId(),
                AgentRole.CODE_REVIEWER,
                AgentResultType.REVIEW,
                markdown,
                agentResultService.toJson(persisted)
        );

        if (task.getAssignee() != null) {
            Team team = task.getSprint() != null ? task.getSprint().getTeam()
                    : task.getBacklog() != null ? task.getBacklog().getTeam() : null;
            if (team != null) {
                AgentNotification notification = new AgentNotification();
                notification.setTask(task);
                notification.setTeam(team);
                notification.setTargetUser(task.getAssignee());
                notification.setAgentRole(AgentRole.CODE_REVIEWER);
                notification.setMessage("Prüfstand Review-Feedback: " + accepted.size() +
                        " Befund(e) für Task '" + task.getTitle() + "' eingetroffen.");
                agentNotificationRepository.save(notification);
            }
        }

        UUID receiptId = UUID.randomUUID();
        // Flush so JDBC sees the just-saved comment/result rows (FK on agent_handoff_receipts).
        entityManager.flush();
        try {
            jdbcTemplate.update("""
                    INSERT INTO agent_handoff_receipts
                        (idempotency_key, id, task_id, comment_id, result_id, commit_sha, findings_count)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """,
                    key,
                    receiptId,
                    task.getId(),
                    savedComment.getId(),
                    agentResult.getId(),
                    commitSha(handoff),
                    accepted.size());
        } catch (DuplicateKeyException ex) {
            AgentHandoffReceipt raced = findReceipt(key).orElseThrow(() ->
                    new ReviewHandoffRetryableException("Empfang vorübergehend nicht möglich.", ex));
            throw new ReviewHandoffDuplicateException(acceptedFrom(raced, true, List.of()));
        }

        if (eventOutbox != null) {
            if (accepted.isEmpty()) {
                eventOutbox.enqueueReviewFeedback(task.getId(), receiptId.toString(), "accepted", "actor");
            } else {
                for (ReviewFindingDto finding : accepted) {
                    String fid = finding.id() != null && !finding.id().isBlank()
                            ? finding.id()
                            : (finding.ruleId() != null ? finding.ruleId() : receiptId.toString());
                    eventOutbox.enqueueReviewFeedback(task.getId(), fid, "accepted", "actor");
                }
            }
        }

        return acceptedFrom(
                new AgentHandoffReceipt(receiptId, task.getId(), savedComment.getId(), agentResult.getId(), accepted.size()),
                false,
                split.rejected());
    }

    private Optional<AgentHandoffReceipt> findReceipt(String key) {
        List<AgentHandoffReceipt> rows = jdbcTemplate.query(
                "SELECT id, task_id, comment_id, result_id, findings_count FROM agent_handoff_receipts WHERE idempotency_key = ?",
                (rs, rowNum) -> new AgentHandoffReceipt(
                        rs.getObject("id", UUID.class),
                        rs.getObject("task_id", UUID.class),
                        rs.getObject("comment_id", UUID.class),
                        rs.getObject("result_id", UUID.class),
                        rs.getInt("findings_count")),
                key);
        if (rows == null || rows.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(rows.get(0));
    }

    private ReviewFeedbackResultDto acceptedFrom(AgentHandoffReceipt receipt, boolean duplicate, List<String> rejected) {
        String summary;
        if (duplicate) {
            summary = "Bereits quittiert.";
        } else if (receipt.findingsCount() == 0) {
            summary = "Keine Befunde gemeldet.";
        } else {
            summary = receipt.findingsCount() + " Befund(e) verarbeitet und dem Work Item zugewiesen.";
        }
        return new ReviewFeedbackResultDto(
                receipt.taskId(),
                receipt.findingsCount(),
                receipt.commentId(),
                receipt.resultId(),
                "ACCEPTED",
                summary,
                receipt.id(),
                duplicate,
                "accepted",
                rejected
        );
    }

    private String resolveIdempotencyKey(UUID explicitTaskId, AgentHandoffDto handoff) {
        String presented = handoff.handoffId();
        if (presented != null && HANDOFF_ID.matcher(presented.trim()).matches()) {
            return presented.trim();
        }
        UUID taskId = resolveTaskId(explicitTaskId, handoff);
        String project = firstText(
                handoff.source() == null ? null : handoff.source().project(),
                handoff.report() == null ? null : handoff.report().project());
        String commit = firstText(
                handoff.source() == null ? null : handoff.source().commitSha(),
                handoff.report() == null ? null : handoff.report().commitSha());
        if (project == null || commit == null) {
            throw new IllegalArgumentException(
                    "project und commit_sha sind erforderlich, wenn handoff_id fehlt.");
        }
        String material = project + "\n" + commit.toLowerCase(Locale.ROOT) + "\n" + taskId;
        return "derived:" + sha256Hex(material);
    }

    private FindingSplit splitFindings(List<ReviewFindingDto> findings) {
        List<ReviewFindingDto> accepted = new ArrayList<>();
        List<String> rejected = new ArrayList<>();
        for (int index = 0; index < findings.size(); index++) {
            String reason = rejectionReason(findings.get(index));
            if (reason == null) {
                accepted.add(findings.get(index));
            } else {
                rejected.add(index + ": " + reason);
            }
        }
        return new FindingSplit(List.copyOf(accepted), List.copyOf(rejected));
    }

    private String rejectionReason(ReviewFindingDto finding) {
        if (finding.file() == null || finding.file().isBlank()) {
            return "file missing";
        }
        if (finding.line() != null && finding.line() < 1) {
            return "line invalid";
        }
        if (finding.severity() != null && !finding.severity().isBlank()) {
            String severity = finding.severity().trim().toUpperCase(Locale.ROOT);
            if (!SEVERITIES.contains(severity)) {
                return "severity invalid";
            }
        }
        boolean messageBlank = finding.message() == null || finding.message().isBlank();
        boolean explanationBlank = finding.explanation() == null || finding.explanation().isBlank();
        boolean titleBlank = finding.title() == null || finding.title().isBlank();
        if (messageBlank && explanationBlank && titleBlank) {
            return "text missing";
        }
        return null;
    }

    private AgentHandoffDto acceptedPayload(AgentHandoffDto handoff, List<ReviewFindingDto> accepted) {
        boolean fromReport = handoff.report() != null
                && handoff.report().findings() != null
                && !handoff.report().findings().isEmpty();
        HandoffReportDto report = handoff.report();
        List<ReviewFindingDto> topLevel = null;
        if (fromReport) {
            report = new HandoffReportDto(
                    report.schemaVersion(),
                    report.project(),
                    report.commitSha(),
                    report.ruleVersion(),
                    List.copyOf(accepted));
        } else {
            topLevel = List.copyOf(accepted);
        }
        return new AgentHandoffDto(
                handoff.handoffVersion(),
                handoff.source(),
                report,
                handoff.delivery(),
                topLevel,
                handoff.handoffId());
    }

    private String commitSha(AgentHandoffDto handoff) {
        String commit = firstText(
                handoff.source() == null ? null : handoff.source().commitSha(),
                handoff.report() == null ? null : handoff.report().commitSha());
        if (commit == null) {
            return null;
        }
        return commit.length() <= 64 ? commit : commit.substring(0, 64);
    }

    private static String firstText(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }

    private static String sha256Hex(String material) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(material.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 nicht verfügbar", ex);
        }
    }

    private UUID resolveTaskId(UUID explicitTaskId, AgentHandoffDto handoff) {
        if (explicitTaskId != null) {
            return explicitTaskId;
        }
        if (handoff.source() != null && handoff.source().taskId() != null && !handoff.source().taskId().isBlank()) {
            try {
                return UUID.fromString(handoff.source().taskId().trim());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Ungültige UUID in source.task_id: " + handoff.source().taskId());
            }
        }
        throw new IllegalArgumentException("Keine taskId im Pfad oder im source.task_id angegeben.");
    }

    private String formatFeedbackMarkdown(AgentHandoffDto handoff, List<ReviewFindingDto> findings) {
        StringBuilder sb = new StringBuilder();
        sb.append("### 🔍 Prüfstand Review-Feedback\n\n");

        if (handoff.source() != null) {
            HandoffSourceDto src = handoff.source();
            if (src.system() != null) sb.append("**System:** `").append(src.system()).append("` | ");
            if (src.project() != null) sb.append("**Projekt:** `").append(src.project()).append("` | ");
            if (src.commitSha() != null) sb.append("**Commit:** `").append(src.commitSha()).append("`");
            sb.append("\n\n");
        }

        sb.append("**Anzahl Befunde:** ").append(findings.size()).append("\n\n");

        if (findings.isEmpty()) {
            sb.append("✅ Keine Auffälligkeiten im Prüfstand festgestellt.\n");
            return sb.toString();
        }

        sb.append("| Datei | Zeile | Schwere | Regel / Befund |\n");
        sb.append("|---|---|---|---|\n");
        for (ReviewFindingDto f : findings) {
            String file = f.file() != null ? "`" + f.file() + "`" : "-";
            String line = f.line() != null ? String.valueOf(f.line()) : "-";
            String sev = f.effectiveSeverity();
            String msg = f.effectiveMessage();
            if (f.ruleId() != null && !f.ruleId().isBlank()) {
                msg = "**" + f.ruleId() + "**: " + msg;
            }
            sb.append("| ").append(file).append(" | ").append(line).append(" | ").append(sev).append(" | ").append(msg.replace("|", "\\|")).append(" |\n");
        }
        sb.append("\n");

        sb.append("#### Detailübersicht:\n\n");
        int index = 1;
        for (ReviewFindingDto f : findings) {
            sb.append(index++).append(". ");
            if (f.title() != null && !f.title().isBlank()) {
                sb.append("**").append(f.title()).append("** ");
            } else if (f.ruleId() != null) {
                sb.append("**").append(f.ruleId()).append("** ");
            }

            sb.append("(`").append(f.file() != null ? f.file() : "unbekannt");
            if (f.line() != null) {
                sb.append(":").append(f.line());
            }
            sb.append("`)\n");

            sb.append("   - **Schweregrad:** ").append(f.effectiveSeverity());
            if (f.category() != null) sb.append(" | **Kategorie:** ").append(f.category());
            if (f.confidence() != null) sb.append(" | **Konfidenz:** ").append(f.confidence());
            sb.append("\n");

            if (f.explanation() != null && !f.explanation().isBlank()) {
                sb.append("   - **Erklärung:** ").append(f.explanation()).append("\n");
            }
            if (f.message() != null && !f.message().isBlank() && !f.message().equals(f.explanation())) {
                sb.append("   - **Hinweis:** ").append(f.message()).append("\n");
            }
            sb.append("\n");
        }

        return sb.toString().trim();
    }

    private record FindingSplit(List<ReviewFindingDto> accepted, List<String> rejected) {}
}
