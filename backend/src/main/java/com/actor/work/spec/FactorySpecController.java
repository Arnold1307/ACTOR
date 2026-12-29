package com.actor.work.spec;

import com.actor.work.receipt.Received;
import com.actor.work.receipt.ReceiptService;
import com.actor.work.receipt.RejectedReceiptException;
import com.actor.work.review.ReviewFeedbackController;
import de.sdlc.contracts.factoryspec.FactorySpecException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.UUID;

@RestController
@Tag(name = "Factory-Spec Importer", description = "Import von factory-spec/v1 Spezifikationen als Work Items mit Akzeptanzkriterien")
public class FactorySpecController {

    public static final String EVENT_ID_HEADER = "X-SDLC-Event-Id";

    private final FactorySpecImportService importService;
    private final ReceiptService receiptService;
    private final String configuredToken;

    @Autowired
    public FactorySpecController(FactorySpecImportService importService, ReceiptService receiptService) {
        this(importService, receiptService, System.getenv("ACTOR_HANDOFF_TOKEN"));
    }

    public FactorySpecController(FactorySpecImportService importService, ReceiptService receiptService, String configuredToken) {
        this.importService = importService;
        this.receiptService = receiptService;
        this.configuredToken = configuredToken;
    }

    FactorySpecController(FactorySpecImportService importService, String configuredToken) {
        this(importService, null, configuredToken);
    }

    @PostMapping("/api/v1/work/specs/import")
    @Operation(summary = "Importiert eine factory-spec/v1 Markdown-Spezifikation")
    public ResponseEntity<?> importSpec(
            @RequestHeader(value = ReviewFeedbackController.HANDOFF_TOKEN_HEADER, required = false) String handoffToken,
            @RequestHeader(value = EVENT_ID_HEADER, required = false) UUID eventId,
            @RequestHeader(value = ReceiptService.TRACE_ID_HEADER, required = false) String eventTraceId,
            @RequestHeader(value = "traceparent", required = false) String traceparent,
            @Valid @RequestBody FactorySpecImportRequest request,
            @RequestParam(required = false) UUID teamId,
            Authentication authentication
    ) {
        if (!serviceTokenAccepted(handoffToken)) {
            return unauthorized();
        }
        UUID creatorId = extractUserId(authentication);
        FactorySpecImportRequest effectiveReq = (teamId != null && request.teamId() == null)
                ? new FactorySpecImportRequest(teamId, request.backlogId(), request.sprintId(), request.markdown(), request.priority(), request.column())
                : request;

        if (receiptService != null) {
            Received<FactorySpecImportResponse> received = receiptService.receive(
                    eventId,
                    "/api/v1/work/specs/import",
                    eventTraceId,
                    traceparent != null && !traceparent.isBlank(),
                    () -> importService.importSpec(effectiveReq, creatorId)
            );
            if (received.isDuplicate()) {
                FactorySpecImportResponse dup = new FactorySpecImportResponse(
                        null, null, null, null, 0, null, null, null, null, 0, true, received.receipt()
                );
                return ResponseEntity.ok(dup);
            }
            FactorySpecImportResponse response = received.body().withReceipt(received.receipt());
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        }

        FactorySpecImportResponse response = importService.importSpec(effectiveReq, creatorId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/api/v1/teams/{teamId}/specs/import")
    @Operation(summary = "Importiert eine factory-spec/v1 Spezifikation direkt für ein spezifisches Team")
    public ResponseEntity<?> importSpecForTeam(
            @RequestHeader(value = ReviewFeedbackController.HANDOFF_TOKEN_HEADER, required = false) String handoffToken,
            @RequestHeader(value = EVENT_ID_HEADER, required = false) UUID eventId,
            @RequestHeader(value = ReceiptService.TRACE_ID_HEADER, required = false) String eventTraceId,
            @RequestHeader(value = "traceparent", required = false) String traceparent,
            @PathVariable UUID teamId,
            @Valid @RequestBody FactorySpecImportRequest request,
            Authentication authentication
    ) {
        if (!serviceTokenAccepted(handoffToken)) {
            return unauthorized();
        }
        UUID creatorId = extractUserId(authentication);
        FactorySpecImportRequest teamReq = new FactorySpecImportRequest(
                teamId,
                request.backlogId(),
                request.sprintId(),
                request.markdown(),
                request.priority(),
                request.column()
        );

        if (receiptService != null) {
            Received<FactorySpecImportResponse> received = receiptService.receive(
                    eventId,
                    "/api/v1/teams/" + teamId + "/specs/import",
                    eventTraceId,
                    traceparent != null && !traceparent.isBlank(),
                    () -> importService.importSpec(teamReq, creatorId)
            );
            if (received.isDuplicate()) {
                FactorySpecImportResponse dup = new FactorySpecImportResponse(
                        null, null, null, null, 0, null, null, null, null, 0, true, received.receipt()
                );
                return ResponseEntity.ok(dup);
            }
            FactorySpecImportResponse response = received.body().withReceipt(received.receipt());
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        }

        FactorySpecImportResponse response = importService.importSpec(teamReq, creatorId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /** Abgelehnte Übergabe mit Empfangsbestätigung (sdlc-receipt/v1). */
    @ExceptionHandler(RejectedReceiptException.class)
    public ResponseEntity<Map<String, Object>> handleRejectedReceipt(RejectedReceiptException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "code", ex.getCode(),
                        "message", ex.getMessage() != null ? ex.getMessage() : ex.getCode(),
                        "receipt", ex.getReceipt()
                ));
    }

    /** Fehler der Spec-Pruefung (Vertragspaket) als 400 mit festem Fehlercode. */
    @ExceptionHandler(FactorySpecException.class)
    public ResponseEntity<Map<String, String>> handleSpecRejected(FactorySpecException ex) {
        String code = ex.code().name();
        String message = ex.getMessage() != null ? ex.getMessage() : code;
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("code", code, "message", message));
    }

    private boolean serviceTokenAccepted(String presentedToken) {
        if (configuredToken == null || configuredToken.isBlank()) {
            return false;
        }
        byte[] expected = configuredToken.getBytes(StandardCharsets.UTF_8);
        byte[] actual = presentedToken == null ? new byte[0] : presentedToken.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, actual);
    }

    private static ResponseEntity<Map<String, String>> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("message", "Dienst-Token fehlt oder ist ungültig."));
    }

    private UUID extractUserId(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) return null;
        try {
            return UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
