package com.actor.work.review;

import com.actor.shared.exception.GlobalExceptionHandler;
import com.actor.shared.exception.ResourceNotFoundException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ReviewFeedbackControllerTest {

    private static final String HANDOFF_TOKEN = "test-handoff-token";

    @Mock
    private ReviewFeedbackService feedbackService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ReviewFeedbackController(feedbackService, HANDOFF_TOKEN)).build();
        objectMapper = new ObjectMapper();
    }

    @Test
    @DisplayName("POST /api/v1/work/agent-handoff accepts agent-handoff payload")
    void receiveAgentHandoff_returnsOk() throws Exception {
        UUID taskId = UUID.randomUUID();
        UUID receiptId = UUID.randomUUID();
        ReviewFeedbackResultDto resultDto = new ReviewFeedbackResultDto(
                taskId, 2, UUID.randomUUID(), UUID.randomUUID(), "ACCEPTED", "2 findings processed",
                receiptId, false, "accepted", List.of()
        );

        when(feedbackService.processReviewFeedback(any(), any())).thenReturn(resultDto);

        ReviewFindingDto finding = new ReviewFindingDto(
                "F-1", "sec-rule", "src/Auth.java", 12, "sec", "HIGH", 0.9, "Secret", "Secret leaked", null, null, "open"
        );
        HandoffSourceDto source = new HandoffSourceDto("pruefstand", "app", "sha-1", "mr-1", taskId.toString());
        HandoffReportDto report = new HandoffReportDto(2, "app", "sha-1", "v1", List.of(finding));
        AgentHandoffDto handoff = new AgentHandoffDto(1, source, report, null, null, null);

        mockMvc.perform(post("/api/v1/work/agent-handoff")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(handoff)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId").value(taskId.toString()))
                .andExpect(jsonPath("$.findingsCount").value(2))
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.disposition").value("accepted"))
                .andExpect(jsonPath("$.duplicate").value(false))
                .andExpect(jsonPath("$.receiptId").value(receiptId.toString()))
                .andExpect(jsonPath("$.rejectedFindings").isEmpty());
    }

    @Test
    @DisplayName("POST /api/v1/work/agent-handoff accepts source.merge_commit")
    void receiveAgentHandoff_acceptsMergeCommitInSource() throws Exception {
        UUID taskId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        when(feedbackService.processReviewFeedback(any(), any())).thenReturn(accepted(taskId));

        mockMvc.perform(post("/api/v1/work/agent-handoff")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "handoff_version": 1,
                                  "source": {
                                    "system": "pruefstand",
                                    "project": "payments",
                                    "commit_sha": "abc1234",
                                    "merge_commit": "9f8e7d6c5b4a",
                                    "task_id": "11111111-1111-1111-1111-111111111111"
                                  },
                                  "report": {
                                    "schema_version": 1,
                                    "project": "payments",
                                    "commit_sha": "abc1234",
                                    "rule_version": "2026.1",
                                    "findings": []
                                  },
                                  "delivery": {
                                    "status": "prepared",
                                    "human_review_required": true
                                  }
                                }
                                """))
                .andExpect(status().isOk());

        verify(feedbackService).processReviewFeedback(any(), any());
    }

    @Test
    @DisplayName("POST /api/v1/work/agent-handoff antwortet mit 400, wenn source.merge_commit ungueltig ist")
    void receiveAgentHandoff_invalidMergeCommitReturnsBadRequest() throws Exception {
        MockMvc advised = MockMvcBuilders.standaloneSetup(new ReviewFeedbackController(feedbackService, HANDOFF_TOKEN))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        String message = "source.merge_commit muss 7 bis 64 Kleinbuchstaben-Hex-Zeichen sein.";
        when(feedbackService.processReviewFeedback(any(), any())).thenThrow(new IllegalArgumentException(message));

        advised.perform(post("/api/v1/work/agent-handoff")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "handoff_version": 1,
                                  "source": {
                                    "system": "pruefstand",
                                    "project": "payments",
                                    "commit_sha": "abc1234",
                                    "merge_commit": "ABC1234",
                                    "task_id": "11111111-1111-1111-1111-111111111111"
                                  },
                                  "report": {
                                    "schema_version": 1,
                                    "project": "payments",
                                    "commit_sha": "abc1234",
                                    "rule_version": "2026.1",
                                    "findings": []
                                  },
                                  "delivery": {
                                    "status": "prepared",
                                    "human_review_required": true
                                  }
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value(message));

        verify(feedbackService).processReviewFeedback(any(), any());
    }

    @Test
    @DisplayName("POST /api/v1/work/agent-handoff accepts the Prüfstand dispatcher JSON shape")
    void receiveAgentHandoff_acceptsPruefstandDispatcherJson() throws Exception {
        UUID taskId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        when(feedbackService.processReviewFeedback(any(), any())).thenReturn(accepted(taskId));

        mockMvc.perform(post("/api/v1/work/agent-handoff")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "handoff_version": 1,
                                  "handoff_id": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
                                  "source": {
                                    "system": "pruefstand",
                                    "project": "payments",
                                    "commit_sha": "abc1234",
                                    "merge_request_iid": "15",
                                    "task_id": "11111111-1111-1111-1111-111111111111"
                                  },
                                  "report": {
                                    "schema_version": 1,
                                    "project": "payments",
                                    "commit_sha": "abc1234",
                                    "rule_version": "2026.1",
                                    "findings": [{
                                      "id": "f1",
                                      "rule_id": "sec.secret",
                                      "file": "src/Pay.java",
                                      "line": 12,
                                      "severity": "HIGH",
                                      "title": "Secret",
                                      "message": "Token found",
                                      "evidence": "DO-NOT-LEAK"
                                    }]
                                  },
                                  "delivery": {
                                    "status": "prepared",
                                    "human_review_required": true
                                  }
                                }
                                """))
                .andExpect(status().isOk());

        ArgumentCaptor<AgentHandoffDto> captor = ArgumentCaptor.forClass(AgentHandoffDto.class);
        verify(feedbackService).processReviewFeedback(any(), captor.capture());
        AgentHandoffDto handoff = captor.getValue();
        ReviewFindingDto finding = handoff.report().findings().get(0);

        assertThat(handoff.handoffId()).isEqualTo("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
        assertThat(handoff.source().project()).isEqualTo("payments");
        assertThat(handoff.source().commitSha()).isEqualTo("abc1234");
        assertThat(handoff.report().findings()).hasSize(1);
        assertThat(finding.file()).isEqualTo("src/Pay.java");
        assertThat(finding.ruleId()).isEqualTo("sec.secret");
        assertThat(finding.message()).isEqualTo("Token found");
        assertThat(handoff.allFindings()).containsExactly(finding);
    }

    @Test
    @DisplayName("POST /api/v1/work/tasks/{taskId}/review-feedback accepts taskId in path")
    void receiveReviewFeedbackForTask_returnsOk() throws Exception {
        UUID taskId = UUID.randomUUID();
        ReviewFeedbackResultDto resultDto = new ReviewFeedbackResultDto(
                taskId, 1, UUID.randomUUID(), UUID.randomUUID(), "ACCEPTED", "1 finding processed",
                UUID.randomUUID(), false, "accepted", List.of()
        );

        when(feedbackService.processReviewFeedback(eq(taskId), any())).thenReturn(resultDto);

        ReviewFindingDto finding = new ReviewFindingDto(
                "F-1", "code-smell", "src/App.java", 99, "maintainability", "LOW", 0.7, "Duplication", "Duplicate logic", null, null, "open"
        );
        AgentHandoffDto handoff = new AgentHandoffDto(1, null, null, null, List.of(finding), null);

        mockMvc.perform(post("/api/v1/work/tasks/" + taskId + "/review-feedback")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(handoff)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId").value(taskId.toString()))
                .andExpect(jsonPath("$.findingsCount").value(1))
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.disposition").value("accepted"));
    }

    @Test
    @DisplayName("Null, empty, or blank configured token rejects the call with 401")
    void receiveAgentHandoff_blankTokenDoesNotRequireHeader() throws Exception {
        UUID taskId = UUID.randomUUID();
        String body = payload(taskId);
        for (String configured : new String[] {null, "", "  "}) {
            MockMvc guarded = MockMvcBuilders.standaloneSetup(new ReviewFeedbackController(feedbackService, configured)).build();
            guarded.perform(post("/api/v1/work/agent-handoff")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.disposition").value("rejected"));
            guarded.perform(post("/api/v1/work/agent-handoff")
                            .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, "  ")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.disposition").value("rejected"));
        }
        verify(feedbackService, never()).processReviewFeedback(any(), any());
    }

    @Test
    @DisplayName("Configured handoff token is required and a match returns 200")
    void receiveAgentHandoff_requiresConfiguredToken() throws Exception {
        MockMvc guarded = MockMvcBuilders.standaloneSetup(new ReviewFeedbackController(feedbackService, HANDOFF_TOKEN)).build();
        UUID taskId = UUID.randomUUID();
        String body = payload(taskId);

        guarded.perform(post("/api/v1/work/agent-handoff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.disposition").value("rejected"))
                .andExpect(jsonPath("$.status").value("REJECTED"));

        guarded.perform(post("/api/v1/work/agent-handoff")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, "other-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.disposition").value("rejected"));

        guarded.perform(post("/api/v1/work/tasks/" + taskId + "/review-feedback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.disposition").value("rejected"))
                .andExpect(jsonPath("$.status").value("REJECTED"));

        verify(feedbackService, never()).processReviewFeedback(any(), any());

        when(feedbackService.processReviewFeedback(any(), any())).thenReturn(accepted(taskId));
        guarded.perform(post("/api/v1/work/agent-handoff")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disposition").value("accepted"))
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }

    @Test
    @DisplayName("POST /api/v1/work/tasks/{taskId}/review-feedback without the handoff header returns 401")
    void receiveReviewFeedbackForTask_missingHeaderIsUnauthorized() throws Exception {
        UUID taskId = UUID.randomUUID();
        mockMvc.perform(post("/api/v1/work/tasks/" + taskId + "/review-feedback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload(taskId)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.disposition").value("rejected"))
                .andExpect(jsonPath("$.status").value("REJECTED"));

        verify(feedbackService, never()).processReviewFeedback(any(), any());
    }

    @Test
    @DisplayName("Null, empty, or blank configured token rejects review-feedback with 401")
    void receiveReviewFeedbackForTask_blankConfiguredTokenIsUnauthorized() throws Exception {
        UUID taskId = UUID.randomUUID();
        String body = payload(taskId);
        for (String configured : new String[] {null, "", "  "}) {
            MockMvc guarded = MockMvcBuilders.standaloneSetup(new ReviewFeedbackController(feedbackService, configured)).build();
            guarded.perform(post("/api/v1/work/tasks/" + taskId + "/review-feedback")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.disposition").value("rejected"));
        }
        verify(feedbackService, never()).processReviewFeedback(any(), any());
    }

    @Test
    @DisplayName("All-invalid findings map to HTTP 422")
    void receiveAgentHandoff_allInvalidFindingsAreUnprocessable() throws Exception {
        when(feedbackService.processReviewFeedback(any(), any()))
                .thenThrow(new ReviewFindingsRejectedException(List.of("0: file missing")));

        mockMvc.perform(post("/api/v1/work/agent-handoff")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload(UUID.randomUUID())))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.disposition").value("rejected"))
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectedFindings[0]").value("0: file missing"))
                .andExpect(jsonPath("$.duplicate").value(false))
                .andExpect(jsonPath("$.findingsCount").value(0));
    }

    @Test
    @DisplayName("Unknown task maps to HTTP 404")
    void receiveAgentHandoff_missingTaskIsNotFound() throws Exception {
        UUID taskId = UUID.randomUUID();
        when(feedbackService.processReviewFeedback(eq(taskId), any()))
                .thenThrow(new ResourceNotFoundException("Task not found: " + taskId));

        mockMvc.perform(post("/api/v1/work/agent-handoff")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        .param("taskId", taskId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload(taskId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.disposition").value("rejected"))
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.taskId").value(taskId.toString()));
    }

    @Test
    @DisplayName("Retryable data-access failure maps to HTTP 503")
    void receiveAgentHandoff_retryableFailureIsServiceUnavailable() throws Exception {
        when(feedbackService.processReviewFeedback(any(), any()))
                .thenThrow(new ReviewHandoffRetryableException("Empfang vorübergehend nicht möglich.", null));

        mockMvc.perform(post("/api/v1/work/agent-handoff")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload(UUID.randomUUID())))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.disposition").value("retryable"))
                .andExpect(jsonPath("$.status").value("RETRYABLE"))
                .andExpect(jsonPath("$.duplicate").value(false));
    }

    @Test
    @DisplayName("Duplicate-key race rolls back and still returns the stored receipt")
    void receiveAgentHandoff_duplicateRaceReturnsStoredReceipt() throws Exception {
        UUID taskId = UUID.randomUUID();
        UUID receiptId = UUID.randomUUID();
        UUID commentId = UUID.randomUUID();
        UUID resultId = UUID.randomUUID();
        ReviewFeedbackResultDto stored = new ReviewFeedbackResultDto(
                taskId, 0, commentId, resultId, "ACCEPTED", "Bereits quittiert.",
                receiptId, true, "accepted", List.of()
        );
        when(feedbackService.processReviewFeedback(any(), any()))
                .thenThrow(new ReviewHandoffDuplicateException(stored));

        mockMvc.perform(post("/api/v1/work/agent-handoff")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload(taskId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicate").value(true))
                .andExpect(jsonPath("$.disposition").value("accepted"))
                .andExpect(jsonPath("$.receiptId").value(receiptId.toString()))
                .andExpect(jsonPath("$.commentId").value(commentId.toString()))
                .andExpect(jsonPath("$.resultId").value(resultId.toString()));
    }

    private ReviewFeedbackResultDto accepted(UUID taskId) {
        return new ReviewFeedbackResultDto(
                taskId, 0, UUID.randomUUID(), UUID.randomUUID(), "ACCEPTED", "Keine Befunde gemeldet.",
                UUID.randomUUID(), false, "accepted", List.of()
        );
    }

    private String payload(UUID taskId) throws Exception {
        HandoffSourceDto source = new HandoffSourceDto("pruefstand", "app", "sha-1", null, taskId.toString());
        AgentHandoffDto handoff = new AgentHandoffDto(1, source, null, null, List.of(), "a".repeat(64));
        return objectMapper.writeValueAsString(handoff);
    }
}
