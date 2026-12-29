package com.actor.work.review;

import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.work.receipt.Received;
import com.actor.work.receipt.ReceiptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.UUID;

@RestController
@Tag(name = "Review Feedback", description = "Empfang von Prüfstand Review-Feedback (agent-handoff.json)")
public class ReviewFeedbackController {

    public static final String HANDOFF_TOKEN_HEADER = "X-Actor-Handoff-Token";
    public static final String EVENT_ID_HEADER = "X-SDLC-Event-Id";

    private final ReviewFeedbackService feedbackService;
    private final ReceiptService receiptService;
    private final String configuredToken;

    @Autowired
    public ReviewFeedbackController(ReviewFeedbackService feedbackService, ReceiptService receiptService) {
        this(feedbackService, receiptService, System.getenv("ACTOR_HANDOFF_TOKEN"));
    }

    public ReviewFeedbackController(ReviewFeedbackService feedbackService, ReceiptService receiptService, String configuredToken) {
        this.feedbackService = feedbackService;
        this.receiptService = receiptService;
        this.configuredToken = configuredToken;
    }

    ReviewFeedbackController(ReviewFeedbackService feedbackService, String configuredToken) {
        this(feedbackService, null, configuredToken);
    }

    @PostMapping("/api/v1/work/agent-handoff")
    @Operation(summary = "Empfängt ein agent-handoff.json aus dem Prüfstand und ordnet Befunde dem Work Item zu")
    public ResponseEntity<ReviewFeedbackResultDto> receiveAgentHandoff(
            @RequestHeader(value = HANDOFF_TOKEN_HEADER, required = false) String handoffToken,
            @RequestHeader(value = EVENT_ID_HEADER, required = false) UUID eventId,
            @RequestHeader(value = ReceiptService.TRACE_ID_HEADER, required = false) String eventTraceId,
            @RequestHeader(value = "traceparent", required = false) String traceparent,
            @RequestBody AgentHandoffDto handoff,
            @RequestParam(required = false) UUID taskId
    ) {
        return receive(taskId, handoff, handoffToken, eventId, eventTraceId, traceparent, "/api/v1/work/agent-handoff");
    }

    @PostMapping("/api/v1/work/tasks/{taskId}/review-feedback")
    @Operation(summary = "Empfängt Review-Feedback für einen konkreten Task")
    public ResponseEntity<ReviewFeedbackResultDto> receiveReviewFeedbackForTask(
            @RequestHeader(value = HANDOFF_TOKEN_HEADER, required = false) String handoffToken,
            @RequestHeader(value = EVENT_ID_HEADER, required = false) UUID eventId,
            @RequestHeader(value = ReceiptService.TRACE_ID_HEADER, required = false) String eventTraceId,
            @RequestHeader(value = "traceparent", required = false) String traceparent,
            @PathVariable UUID taskId,
            @RequestBody AgentHandoffDto handoff
    ) {
        return receive(taskId, handoff, handoffToken, eventId, eventTraceId, traceparent, "/api/v1/work/tasks/" + taskId + "/review-feedback");
    }

    private ResponseEntity<ReviewFeedbackResultDto> receive(
            UUID taskId,
            AgentHandoffDto handoff,
            String presentedToken,
            UUID eventId,
            String eventTraceId,
            String traceparent,
            String endpoint
    ) {
        if (!handoffTokenAccepted(presentedToken)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(rejected(taskId, "Handoff-Token fehlt oder ist ungültig.", List.of()));
        }
        try {
            if (receiptService != null) {
                Received<ReviewFeedbackResultDto> received = receiptService.receive(
                        eventId,
                        endpoint,
                        eventTraceId,
                        traceparent != null && !traceparent.isBlank(),
                        () -> feedbackService.processReviewFeedback(taskId, handoff)
                );
                if (received.isDuplicate()) {
                    ReviewFeedbackResultDto dup = new ReviewFeedbackResultDto(
                            taskId, 0, null, null, "DUPLICATE", "Duplikat bereits verarbeitet.",
                            null, true, "duplicate", List.of(), received.receipt()
                    );
                    return ResponseEntity.ok(dup);
                }
                return ResponseEntity.ok(received.body().withReceipt(received.receipt()));
            }
            return ResponseEntity.ok(feedbackService.processReviewFeedback(taskId, handoff));
        } catch (ResourceNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(rejected(taskId, "Task nicht gefunden.", List.of()));
        } catch (ReviewFindingsRejectedException ex) {
            return ResponseEntity.status(422)
                    .body(rejected(taskId, "Alle Befunde sind ungültig.", ex.rejectedFindings()));
        } catch (ReviewHandoffDuplicateException ex) {
            return ResponseEntity.ok(ex.result());
        } catch (ReviewHandoffRetryableException ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(new ReviewFeedbackResultDto(
                            taskId,
                            0,
                            null,
                            null,
                            "RETRYABLE",
                            "Empfang vorübergehend nicht möglich.",
                            null,
                            false,
                            "retryable",
                            List.of()));
        }
    }

    private boolean handoffTokenAccepted(String presentedToken) {
        if (configuredToken == null || configuredToken.isBlank()) {
            return false;
        }
        byte[] expected = configuredToken.getBytes(StandardCharsets.UTF_8);
        byte[] actual = presentedToken == null ? new byte[0] : presentedToken.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, actual);
    }

    private static ReviewFeedbackResultDto rejected(UUID taskId, String summary, List<String> rejectedFindings) {
        return new ReviewFeedbackResultDto(
                taskId,
                0,
                null,
                null,
                "REJECTED",
                summary,
                null,
                false,
                "rejected",
                rejectedFindings);
    }
}
