package com.actor.work.review;

import com.actor.identity.user.User;
import com.actor.team.Team;
import com.actor.work.agent.*;
import com.actor.work.backlog.Backlog;
import com.actor.work.task.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewFeedbackServiceTest {

    private static final String LOCK_SQL = "SELECT pg_advisory_xact_lock(hashtextextended(?, 0))";

    @Mock private TaskRepository taskRepository;
    @Mock private TaskCommentRepository taskCommentRepository;
    @Mock private TaskAgentResultService agentResultService;
    @Mock private AgentRepository agentRepository;
    @Mock private AgentNotificationRepository agentNotificationRepository;
    @Mock private JdbcTemplate jdbcTemplate;
    @Mock private EntityManager entityManager;

    private ReviewFeedbackService service;
    private Task task;
    private UUID taskId;
    private User assignee;
    private Team team;

    @BeforeEach
    void setUp() {
        service = new ReviewFeedbackService(
                taskRepository,
                taskCommentRepository,
                agentResultService,
                agentRepository,
                agentNotificationRepository,
                jdbcTemplate,
                entityManager
        );

        taskId = UUID.randomUUID();
        team = new Team();
        team.setId(UUID.randomUUID());

        Backlog backlog = new Backlog();
        backlog.setTeam(team);

        assignee = new User();
        assignee.setId(UUID.randomUUID());
        assignee.setUsername("coder-dev");

        task = new Task();
        task.setId(taskId);
        task.setTitle("Implement OAuth login");
        task.setBacklog(backlog);
        task.setAssignee(assignee);
    }

    @Test
    @DisplayName("Process agent-handoff.json attaches findings as TaskComment and TaskAgentResult")
    void processReviewFeedback_attachesFindings() {
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));

        Agent reviewerAgent = new Agent();
        reviewerAgent.setRole(AgentRole.CODE_REVIEWER);
        when(agentRepository.findByRole(AgentRole.CODE_REVIEWER)).thenReturn(Optional.of(reviewerAgent));

        when(taskCommentRepository.save(any(TaskComment.class))).thenAnswer(inv -> {
            TaskComment c = inv.getArgument(0);
            c.setId(UUID.randomUUID());
            return c;
        });

        TaskAgentResult dummyResult = new TaskAgentResult();
        dummyResult.setId(UUID.randomUUID());
        when(agentResultService.upsert(eq(taskId), eq(AgentRole.CODE_REVIEWER), eq(AgentResultType.REVIEW), any(), any()))
                .thenReturn(dummyResult);
        when(agentResultService.toJson(any())).thenReturn("{\"findings\":[]}");
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any())).thenReturn(List.of());

        ReviewFindingDto finding1 = new ReviewFindingDto(
                "F-1", "no-hardcoded-secret", "src/Auth.java", 42, "security", "HIGH", 0.95,
                "Hardcoded secret found", "Possible API token exposed", null, "String key = \"xyz\"", "open"
        );
        ReviewFindingDto finding2 = new ReviewFindingDto(
                "F-2", "null-dereference", "src/User.java", 110, "reliability", "MEDIUM", 0.8,
                "Potential NPE", "User might be null before accessing id", null, "user.getId()", "open"
        );

        HandoffSourceDto source = new HandoffSourceDto("pruefstand", "actor-project", "sha-commit-99", "mr-12", taskId.toString());
        HandoffReportDto report = new HandoffReportDto(2, "actor-project", "sha-commit-99", "rules-v1", List.of(finding1, finding2));
        HandoffDeliveryDto delivery = new HandoffDeliveryDto("delivered", true, "2026-11-04T07:00:00Z");

        AgentHandoffDto handoff = new AgentHandoffDto(1, source, report, delivery, null, null);

        ReviewFeedbackResultDto result = service.processReviewFeedback(null, handoff);

        assertThat(result).isNotNull();
        assertThat(result.taskId()).isEqualTo(taskId);
        assertThat(result.findingsCount()).isEqualTo(2);
        assertThat(result.status()).isEqualTo("ACCEPTED");
        assertThat(result.disposition()).isEqualTo("accepted");
        assertThat(result.duplicate()).isFalse();
        assertThat(result.rejectedFindings()).isEmpty();
        assertThat(result.receiptId()).isNotNull();

        ArgumentCaptor<TaskComment> commentCaptor = ArgumentCaptor.forClass(TaskComment.class);
        verify(taskCommentRepository).save(commentCaptor.capture());
        TaskComment comment = commentCaptor.getValue();
        assertThat(comment.getTask()).isEqualTo(task);
        assertThat(comment.getAuthorType()).isEqualTo(CommentAuthorType.AGENT);
        assertThat(comment.getContent()).contains("Prüfstand Review-Feedback");
        assertThat(comment.getContent()).contains("src/Auth.java");
        assertThat(comment.getContent()).contains("42");
        assertThat(comment.getContent()).contains("no-hardcoded-secret");
        assertThat(comment.getContent()).contains("src/User.java");

        verify(agentResultService).upsert(
                eq(taskId),
                eq(AgentRole.CODE_REVIEWER),
                eq(AgentResultType.REVIEW),
                contains("src/Auth.java"),
                any()
        );

        verify(agentNotificationRepository).save(any(AgentNotification.class));
        verify(entityManager).flush();
        verify(jdbcTemplate).update(contains("INSERT INTO agent_handoff_receipts"), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Throws exception if task is not found")
    void processReviewFeedback_taskNotFound() {
        when(taskRepository.findById(taskId)).thenReturn(Optional.empty());
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any())).thenReturn(List.of());

        HandoffSourceDto source = new HandoffSourceDto("pruefstand", "proj", "sha", null, taskId.toString());
        AgentHandoffDto handoff = new AgentHandoffDto(1, source, null, null, List.of(), null);

        assertThatThrownBy(() -> service.processReviewFeedback(taskId, handoff))
                .isInstanceOf(com.actor.shared.exception.ResourceNotFoundException.class);
        verify(taskCommentRepository, never()).save(any());
        verify(jdbcTemplate, never()).update(contains("INSERT INTO agent_handoff_receipts"), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Same handoff_id returns the stored receipt and does not save again")
    void processReviewFeedback_sameHandoffIdIsDuplicate() {
        String handoffId = "a".repeat(64);
        UUID commentId = UUID.randomUUID();
        UUID resultId = UUID.randomUUID();
        UUID receiptId = UUID.randomUUID();

        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(agentRepository.findByRole(AgentRole.CODE_REVIEWER)).thenReturn(Optional.empty());
        when(taskCommentRepository.save(any(TaskComment.class))).thenAnswer(inv -> {
            TaskComment c = inv.getArgument(0);
            c.setId(commentId);
            return c;
        });
        TaskAgentResult storedResult = new TaskAgentResult();
        storedResult.setId(resultId);
        when(agentResultService.upsert(eq(taskId), eq(AgentRole.CODE_REVIEWER), eq(AgentResultType.REVIEW), any(), any()))
                .thenReturn(storedResult);
        when(agentResultService.toJson(any())).thenReturn("{}");
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(handoffId)))
                .thenReturn(List.of())
                .thenReturn(List.of(new AgentHandoffReceipt(receiptId, taskId, commentId, resultId, 1)));

        ReviewFindingDto finding = validFinding("src/Auth.java", "Token exposed");
        AgentHandoffDto handoff = handoff(handoffId, List.of(finding));

        ReviewFeedbackResultDto first = service.processReviewFeedback(taskId, handoff);
        ReviewFeedbackResultDto second = service.processReviewFeedback(taskId, handoff);

        assertThat(first.duplicate()).isFalse();
        assertThat(first.disposition()).isEqualTo("accepted");
        assertThat(first.status()).isEqualTo("ACCEPTED");
        assertThat(first.commentId()).isEqualTo(commentId);
        assertThat(first.resultId()).isEqualTo(resultId);
        assertThat(first.findingsCount()).isEqualTo(1);
        assertThat(first.receiptId()).isNotNull();

        assertThat(second.duplicate()).isTrue();
        assertThat(second.disposition()).isEqualTo("accepted");
        assertThat(second.status()).isEqualTo("ACCEPTED");
        assertThat(second.commentId()).isEqualTo(first.commentId());
        assertThat(second.resultId()).isEqualTo(first.resultId());
        assertThat(second.taskId()).isEqualTo(first.taskId());
        assertThat(second.findingsCount()).isEqualTo(first.findingsCount());
        assertThat(second.receiptId()).isEqualTo(receiptId);

        verify(taskCommentRepository, times(1)).save(any(TaskComment.class));
        verify(agentResultService, times(1)).upsert(any(), any(), any(), any(), any());
        verify(agentNotificationRepository, times(1)).save(any());
        verify(jdbcTemplate, times(1)).update(contains("INSERT INTO agent_handoff_receipts"), any(), any(), any(), any(), any(), any(), any());
        verify(jdbcTemplate, times(2)).queryForObject(eq(LOCK_SQL), eq(Object.class), eq("handoff:" + handoffId));
    }

    @Test
    @DisplayName("Mixed findings persist only the valid one and omit rejected evidence")
    void processReviewFeedback_rejectsInvalidFindingWithoutPersistingEvidence() {
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(taskCommentRepository.save(any(TaskComment.class))).thenAnswer(inv -> {
            TaskComment c = inv.getArgument(0);
            c.setId(UUID.randomUUID());
            return c;
        });
        TaskAgentResult storedResult = new TaskAgentResult();
        storedResult.setId(UUID.randomUUID());
        when(agentResultService.upsert(any(), any(), any(), any(), any())).thenReturn(storedResult);
        when(agentResultService.toJson(any())).thenReturn("{}");
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any())).thenReturn(List.of());

        ReviewFindingDto valid = validFinding("src/Valid.java", "Keep this finding");
        ReviewFindingDto rejected = new ReviewFindingDto(
                "F-bad", "secret-rule", "  ", 0, "security", "NOPE", 0.4,
                "  ", " ", "LEAKED-MESSAGE-BODY", "LEAKED-EVIDENCE", "open"
        );
        AgentHandoffDto handoff = handoff("b".repeat(64), List.of(valid, rejected));

        ReviewFeedbackResultDto result = service.processReviewFeedback(taskId, handoff);

        assertThat(result.disposition()).isEqualTo("accepted");
        assertThat(result.status()).isEqualTo("ACCEPTED");
        assertThat(result.duplicate()).isFalse();
        assertThat(result.findingsCount()).isEqualTo(1);
        assertThat(result.rejectedFindings()).containsExactly("1: file missing");
        assertThat(result.rejectedFindings()).noneMatch(item -> item.contains("LEAKED-EVIDENCE") || item.contains("LEAKED-MESSAGE-BODY"));

        ArgumentCaptor<TaskComment> commentCaptor = ArgumentCaptor.forClass(TaskComment.class);
        verify(taskCommentRepository).save(commentCaptor.capture());
        assertThat(commentCaptor.getValue().getContent()).contains("src/Valid.java");
        assertThat(commentCaptor.getValue().getContent()).doesNotContain("LEAKED-EVIDENCE");
        assertThat(commentCaptor.getValue().getContent()).doesNotContain("LEAKED-MESSAGE-BODY");
        assertThat(commentCaptor.getValue().getContent()).doesNotContain("kept-evidence");

        ArgumentCaptor<Object> payloadCaptor = ArgumentCaptor.forClass(Object.class);
        verify(agentResultService).toJson(payloadCaptor.capture());
        assertThat(payloadCaptor.getValue().toString()).doesNotContain("LEAKED-EVIDENCE");
        assertThat(payloadCaptor.getValue().toString()).doesNotContain("LEAKED-MESSAGE-BODY");
    }

    @Test
    @DisplayName("All findings invalid saves nothing and throws the 422 exception")
    void processReviewFeedback_allFindingsInvalid() {
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any())).thenReturn(List.of());
        ReviewFindingDto rejected = new ReviewFindingDto(
                "F-1", "rule", null, -3, "security", "banana", 0.2,
                null, null, "   ", "SECRET-EVIDENCE", "open"
        );
        AgentHandoffDto handoff = handoff("c".repeat(64), List.of(rejected));

        assertThatThrownBy(() -> service.processReviewFeedback(taskId, handoff))
                .isInstanceOf(ReviewFindingsRejectedException.class)
                .satisfies(ex -> {
                    ReviewFindingsRejectedException rejectedEx = (ReviewFindingsRejectedException) ex;
                    assertThat(rejectedEx.rejectedFindings()).containsExactly("0: file missing");
                    assertThat(rejectedEx.rejectedFindings()).noneMatch(item -> item.contains("SECRET-EVIDENCE"));
                });

        verify(taskCommentRepository, never()).save(any());
        verify(agentResultService, never()).upsert(any(), any(), any(), any(), any());
        verify(agentNotificationRepository, never()).save(any());
        verify(jdbcTemplate, never()).update(contains("INSERT INTO agent_handoff_receipts"), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Empty findings are an accepted review with a receipt")
    void processReviewFeedback_emptyFindingsAccepted() {
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(taskCommentRepository.save(any(TaskComment.class))).thenAnswer(inv -> {
            TaskComment c = inv.getArgument(0);
            c.setId(UUID.randomUUID());
            return c;
        });
        TaskAgentResult storedResult = new TaskAgentResult();
        storedResult.setId(UUID.randomUUID());
        when(agentResultService.upsert(any(), any(), any(), any(), any())).thenReturn(storedResult);
        when(agentResultService.toJson(any())).thenReturn("{}");
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any())).thenReturn(List.of());

        ReviewFeedbackResultDto result = service.processReviewFeedback(taskId, handoff("d".repeat(64), List.of()));

        assertThat(result.disposition()).isEqualTo("accepted");
        assertThat(result.findingsCount()).isEqualTo(0);
        assertThat(result.duplicate()).isFalse();
        assertThat(result.rejectedFindings()).isEmpty();
        verify(taskCommentRepository).save(any(TaskComment.class));
        verify(jdbcTemplate).update(contains("INSERT INTO agent_handoff_receipts"), any(), any(), any(), any(), any(), any(), any());
    }

    @ParameterizedTest(name = "gueltiger source.merge_commit {0} wird angenommen")
    @ValueSource(strings = {
            "a1b2c3d",
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
    })
    @DisplayName("Gueltiger source.merge_commit (7 bis 64 Kleinbuchstaben-Hex) wird angenommen")
    void processReviewFeedback_acceptsValidMergeCommit(String mergeCommit) throws Exception {
        stubAcceptedReview();

        ReviewFeedbackResultDto result = service.processReviewFeedback(taskId, mergeCommitHandoff("\"" + mergeCommit + "\""));

        assertThat(result.status()).isEqualTo("ACCEPTED");
        assertThat(result.disposition()).isEqualTo("accepted");
        verify(jdbcTemplate).update(contains("INSERT INTO agent_handoff_receipts"), any(), any(), any(), any(), any(), any(), any());
    }

    @ParameterizedTest(name = "ungueltiger source.merge_commit {0} wird abgelehnt")
    @ValueSource(strings = {
            "A1B2C3D",
            "a1b2c3",
            "a1b2c3d4e5f6g7",
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef0"
    })
    @DisplayName("Ungueltiger source.merge_commit wird vor jedem Schreibzugriff abgelehnt")
    void processReviewFeedback_rejectsInvalidMergeCommit(String mergeCommit) throws Exception {
        AgentHandoffDto handoff = mergeCommitHandoff("\"" + mergeCommit + "\"");

        assertThatThrownBy(() -> service.processReviewFeedback(taskId, handoff))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("merge_commit");
        verifyNoInteractions(jdbcTemplate, taskRepository, taskCommentRepository);
    }

    @Test
    @DisplayName("Handoff ohne source.merge_commit bleibt gueltig")
    void processReviewFeedback_acceptsHandoffWithoutMergeCommit() throws Exception {
        stubAcceptedReview();

        ReviewFeedbackResultDto result = service.processReviewFeedback(taskId, mergeCommitHandoff(null));

        assertThat(result.status()).isEqualTo("ACCEPTED");
        assertThat(result.disposition()).isEqualTo("accepted");
    }

    private void stubAcceptedReview() {
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(taskCommentRepository.save(any(TaskComment.class))).thenAnswer(inv -> {
            TaskComment c = inv.getArgument(0);
            c.setId(UUID.randomUUID());
            return c;
        });
        TaskAgentResult storedResult = new TaskAgentResult();
        storedResult.setId(UUID.randomUUID());
        when(agentResultService.upsert(any(), any(), any(), any(), any())).thenReturn(storedResult);
        when(agentResultService.toJson(any())).thenReturn("{}");
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any())).thenReturn(List.of());
    }

    /** Baut ein Handoff wie es die Pipeline schreibt; mergeCommitJson ist der JSON-Wert oder null (Feld fehlt). */
    private AgentHandoffDto mergeCommitHandoff(String mergeCommitJson) throws Exception {
        String mergeCommitField = mergeCommitJson == null ? "" : ",\n    \"merge_commit\": " + mergeCommitJson;
        String json = """
                {
                  "handoff_version": 1,
                  "source": {
                    "system": "pruefstand",
                    "project": "actor-project",
                    "commit_sha": "sha-commit-99",
                    "task_id": "%s"%s
                  },
                  "report": {
                    "schema_version": 2,
                    "project": "actor-project",
                    "commit_sha": "sha-commit-99",
                    "rule_version": "rules-v1",
                    "findings": []
                  },
                  "delivery": {"status": "delivered", "human_review_required": true}
                }
                """.formatted(taskId, mergeCommitField);
        return new ObjectMapper().readValue(json, AgentHandoffDto.class);
    }

    @Test
    @DisplayName("Missing project or commit_sha without handoff_id is rejected before any write")
    void processReviewFeedback_missingIdentityWithoutHandoffId() {
        HandoffSourceDto source = new HandoffSourceDto("pruefstand", " ", null, null, taskId.toString());
        AgentHandoffDto handoff = new AgentHandoffDto(1, source, null, null, List.of(), "  ");

        assertThatThrownBy(() -> service.processReviewFeedback(taskId, handoff))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(jdbcTemplate);
        verify(taskCommentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Absent handoff_id derives a sha256 key from project, lowercased commit and task")
    void processReviewFeedback_derivesIdempotencyKey() throws Exception {
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(taskCommentRepository.save(any(TaskComment.class))).thenAnswer(inv -> {
            TaskComment c = inv.getArgument(0);
            c.setId(UUID.randomUUID());
            return c;
        });
        TaskAgentResult storedResult = new TaskAgentResult();
        storedResult.setId(UUID.randomUUID());
        when(agentResultService.upsert(any(), any(), any(), any(), any())).thenReturn(storedResult);
        when(agentResultService.toJson(any())).thenReturn("{}");
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any())).thenReturn(List.of());

        HandoffSourceDto source = new HandoffSourceDto("pruefstand", "Widget", "AbC", null, taskId.toString());
        AgentHandoffDto handoff = new AgentHandoffDto(1, source, null, null, List.of(), null);

        ReviewFeedbackResultDto result = service.processReviewFeedback(null, handoff);

        String material = "Widget\nabc\n" + taskId;
        String expectedKey = "derived:" + sha256Hex(material);
        assertThat(result.duplicate()).isFalse();
        assertThat(result.disposition()).isEqualTo("accepted");
        verify(jdbcTemplate).queryForObject(eq(LOCK_SQL), eq(Object.class), eq("handoff:" + expectedKey));
    }

    @Test
    @DisplayName("Transient data-access failure before a receipt becomes retryable")
    void processReviewFeedback_dataAccessFailureIsRetryable() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Object.class), any()))
                .thenThrow(new DataAccessResourceFailureException("db down"));
        AgentHandoffDto handoff = handoff("e".repeat(64), List.of());

        assertThatThrownBy(() -> service.processReviewFeedback(taskId, handoff))
                .isInstanceOf(ReviewHandoffRetryableException.class);
        verify(taskCommentRepository, never()).save(any());
        verify(jdbcTemplate, never()).update(anyString(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Duplicate-key race re-reads the stored receipt")
    void processReviewFeedback_duplicateKeyRaceReturnsExistingReceipt() {
        String handoffId = "f".repeat(64);
        UUID commentId = UUID.randomUUID();
        UUID resultId = UUID.randomUUID();
        UUID receiptId = UUID.randomUUID();

        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(taskCommentRepository.save(any(TaskComment.class))).thenAnswer(inv -> {
            TaskComment c = inv.getArgument(0);
            c.setId(commentId);
            return c;
        });
        TaskAgentResult storedResult = new TaskAgentResult();
        storedResult.setId(resultId);
        when(agentResultService.upsert(any(), any(), any(), any(), any())).thenReturn(storedResult);
        when(agentResultService.toJson(any())).thenReturn("{}");
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(handoffId)))
                .thenReturn(List.of())
                .thenReturn(List.of(new AgentHandoffReceipt(receiptId, taskId, commentId, resultId, 0)));
        when(jdbcTemplate.update(contains("INSERT INTO agent_handoff_receipts"), any(), any(), any(), any(), any(), any(), any()))
                .thenThrow(new DuplicateKeyException("dup"));

        assertThatThrownBy(() -> service.processReviewFeedback(taskId, handoff(handoffId, List.of())))
                .isInstanceOfSatisfying(ReviewHandoffDuplicateException.class, ex -> {
                    ReviewFeedbackResultDto result = ex.result();
                    assertThat(result.duplicate()).isTrue();
                    assertThat(result.disposition()).isEqualTo("accepted");
                    assertThat(result.commentId()).isEqualTo(commentId);
                    assertThat(result.resultId()).isEqualTo(resultId);
                    assertThat(result.receiptId()).isEqualTo(receiptId);
                    assertThat(result.taskId()).isEqualTo(taskId);
                });
    }

    private AgentHandoffDto handoff(String handoffId, List<ReviewFindingDto> findings) {
        HandoffSourceDto source = new HandoffSourceDto("pruefstand", "actor-project", "AbC123", null, taskId.toString());
        HandoffReportDto report = new HandoffReportDto(1, "actor-project", "AbC123", "rules-v1", findings);
        return new AgentHandoffDto(1, source, report, null, null, handoffId);
    }

    private static ReviewFindingDto validFinding(String file, String message) {
        return new ReviewFindingDto(
                "F-ok", "rule-ok", file, 12, "security", "high", 0.9,
                "Title", "Explanation", message, "kept-evidence", "open"
        );
    }

    private static String sha256Hex(String material) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(material.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(hash);
    }
}
