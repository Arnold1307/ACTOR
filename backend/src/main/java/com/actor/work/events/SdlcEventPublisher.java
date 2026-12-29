package com.actor.work.events;

import com.actor.work.task.TaskColumn;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * WS-06 T4: Emits ACTOR lifecycle events ({@code task.created}, {@code task.done},
 * {@code review.feedback}, {@code merge.approved}) as {@code sdlc-event/v1} envelopes
 * to {@code company-mcp} ({@code POST /api/v1/events}).
 *
 * <p>Skips cleanly without throwing when {@code COMPANY_MCP_EVENTS_URL},
 * {@code COMPANY_MCP_SERVICE_TOKEN}, or {@code COMPANY_MCP_TENANT_ID} is unset.
 */
@Component
public class SdlcEventPublisher {

    public static final String SYSTEM = "actor";
    public static final String TASK_CREATED = "task.created";
    public static final String TASK_DONE = "task.done";
    public static final String REVIEW_FEEDBACK = "review.feedback";
    public static final String MERGE_APPROVED = "merge.approved";

    private static final String EVENTS_PATH = "/api/v1/events";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final Logger LOG = LoggerFactory.getLogger(SdlcEventPublisher.class);

    private final JsonMapper json;
    private final ObjectProvider<Tracer> tracerProvider;
    private final HttpClient http;
    private final Clock clock;
    private final String eventsUrl;
    private final String serviceToken;
    private final String tenantId;
    private final String instance;
    private final AtomicLong undelivered = new AtomicLong();

    @Autowired
    public SdlcEventPublisher(
            JsonMapper json,
            ObjectProvider<Tracer> tracerProvider,
            @Value("${actor.events.url:}") String eventsUrl,
            @Value("${actor.events.token:}") String serviceToken,
            @Value("${actor.events.tenant-id:}") String tenantId,
            @Value("${actor.events.instance:actor-1}") String instance) {
        this(
                json,
                tracerProvider,
                HttpClient.newBuilder().connectTimeout(TIMEOUT).build(),
                Clock.systemUTC(),
                eventsUrl,
                serviceToken,
                tenantId,
                instance);
    }

    SdlcEventPublisher(
            JsonMapper json,
            ObjectProvider<Tracer> tracerProvider,
            HttpClient http,
            Clock clock,
            String eventsUrl,
            String serviceToken,
            String tenantId,
            String instance) {
        this.json = json;
        this.tracerProvider = tracerProvider;
        this.http = http;
        this.clock = clock;
        this.eventsUrl = eventsUrl == null ? "" : eventsUrl.strip();
        this.serviceToken = serviceToken == null ? "" : serviceToken.strip();
        this.tenantId = tenantId == null ? "" : tenantId.strip();
        this.instance = (instance == null || instance.isBlank()) ? "actor-1" : instance.strip();
    }

    public String publishTaskCreated(UUID taskId, String title, TaskColumn column) {
        return emit(TASK_CREATED, taskCreatedPayload(taskId, title, column));
    }

    public String publishTaskDone(UUID taskId, List<String> commits, String mergeCommit) {
        return emit(TASK_DONE, taskDonePayload(taskId, commits, mergeCommit));
    }

    public String publishReviewFeedback(UUID taskId, String findingId, String decision, String by) {
        return emit(REVIEW_FEEDBACK, reviewFeedbackPayload(taskId, findingId, decision, by));
    }

    public String publishMergeApproved(UUID taskId, String mergeCommit, String approvedBy) {
        return emit(MERGE_APPROVED, mergeApprovedPayload(taskId, mergeCommit, approvedBy));
    }

    static Map<String, Object> taskCreatedPayload(UUID taskId, String title, TaskColumn column) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("task_ref", taskId.toString());
        payload.put("title", title == null || title.isBlank() ? "(ohne Titel)" : title);
        payload.put("column", column != null ? column.name() : TaskColumn.REQUIREMENT_ENGINEER.name());
        return payload;
    }

    static Map<String, Object> taskDonePayload(UUID taskId, List<String> commits, String mergeCommit) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("task_ref", taskId.toString());
        payload.put("commits", commits == null ? List.of() : List.copyOf(commits));
        if (mergeCommit != null && !mergeCommit.isBlank()) {
            payload.put("merge_commit", mergeCommit.strip());
        }
        return payload;
    }

    static Map<String, Object> reviewFeedbackPayload(UUID taskId, String findingId, String decision, String by) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("task_ref", taskId.toString());
        payload.put("id", findingId == null || findingId.isBlank() ? "summary" : findingId.strip());
        payload.put("decision", decision == null || decision.isBlank() ? "accepted" : decision.strip());
        payload.put("by", by == null || by.isBlank() ? "actor" : by.strip());
        return payload;
    }

    static Map<String, Object> mergeApprovedPayload(UUID taskId, String mergeCommit, String approvedBy) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("task_ref", taskId.toString());
        payload.put("merge_commit", mergeCommit.strip());
        payload.put("approved_by", approvedBy == null || approvedBy.isBlank() ? "actor" : approvedBy.strip());
        return payload;
    }

    Map<String, Object> buildEnvelope(String eventType, Map<String, Object> payload) {
        return envelope(UUID.randomUUID(), eventType, payload);
    }

    /** Envelope mit fester event_id (Outbox: die id steht schon beim Einreihen fest). */
    Map<String, Object> envelope(UUID eventId, String eventType, Map<String, Object> payload) {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("event_id", eventId.toString());
        envelope.put("event_type", eventType);
        envelope.put("occurred_at", clock.instant().toString());
        envelope.put("trace_id", resolveTraceId());
        envelope.put("source", Map.of("system", SYSTEM, "instance", instance));
        envelope.put("payload", payload);
        return envelope;
    }

    /** Zählt jedes Ereignis, das nicht zugestellt wurde (nicht konfiguriert, HTTP-Fehler, Abbruch). */
    private String emit(String eventType, Map<String, Object> payload) {
        String result = send(eventType, payload);
        if (!"sent".equals(result)) {
            undelivered.incrementAndGet();
        }
        return result;
    }

    private String send(String eventType, Map<String, Object> payload) {
        if (eventsUrl.isEmpty() || serviceToken.isEmpty() || tenantId.isEmpty()) {
            LOG.warn("{} not delivered: missing {}", eventType, missingSettings());
            return "skipped";
        }
        String endpoint = normalizeEndpoint(eventsUrl);
        try {
            byte[] body = json.writeValueAsString(buildEnvelope(eventType, payload))
                    .getBytes(StandardCharsets.UTF_8);
            HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(endpoint))
                    .timeout(TIMEOUT)
                    .header("Content-Type", "application/json")
                    .header("X-Company-Mcp-Token", serviceToken)
                    .header("X-SDLC-Tenant-Id", tenantId);
            String traceparent = currentTraceparent();
            if (traceparent != null) {
                req.header("traceparent", traceparent);
            }
            HttpResponse<Void> response = http.send(
                    req.POST(HttpRequest.BodyPublishers.ofByteArray(body)).build(),
                    HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() == 200 || response.statusCode() == 201) {
                return "sent";
            }
            LOG.warn("{} delivery to {} answered HTTP {}", eventType, endpoint, response.statusCode());
            return "failed";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LOG.warn("{} delivery interrupted", eventType);
            return "failed";
        } catch (Exception e) {
            LOG.warn("{} delivery failed ({})", eventType, e.getClass().getSimpleName());
            return "failed";
        }
    }

    private String resolveTraceId() {
        Tracer tracer = tracerProvider != null ? tracerProvider.getIfAvailable() : null;
        Span span = tracer != null ? tracer.currentSpan() : null;
        if (span != null && span.context() != null) {
            String tid = span.context().traceId();
            if (tid != null && tid.matches("^[0-9a-f]{32}$")) {
                return tid;
            }
        }
        return UUID.randomUUID().toString().replace("-", "");
    }

    private String currentTraceparent() {
        Tracer tracer = tracerProvider != null ? tracerProvider.getIfAvailable() : null;
        Span span = tracer != null ? tracer.currentSpan() : null;
        if (span == null || span.context() == null) {
            return null;
        }
        String tid = span.context().traceId();
        String sid = span.context().spanId();
        if (tid != null && tid.matches("^[0-9a-f]{32}$") && sid != null && sid.matches("^[0-9a-f]{16}$")) {
            return "00-" + tid + "-" + sid + "-01";
        }
        return null;
    }

    /** True, wenn Empfänger, Token und Mandant gesetzt sind. Die Werte selbst werden nie ausgegeben. */
    public boolean configured() {
        return !eventsUrl.isEmpty() && !serviceToken.isEmpty() && !tenantId.isEmpty();
    }

    public long undeliveredCount() {
        return undelivered.get();
    }

    /** Die Outbox meldet hier Einträge, die endgültig nicht zugestellt werden (REJECTED, FAILED). */
    void recordUndelivered() {
        undelivered.incrementAndGet();
    }

    /**
     * Ein einzelner POST für die Outbox. Gibt den HTTP-Status zurück (auch für 4xx/5xx), wirft nur bei
     * Netzwerkfehlern. Wiederholungen und Statuswechsel entscheidet die Outbox.
     */
    int post(UUID eventId, String body) throws IOException, InterruptedException {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(normalizeEndpoint(eventsUrl)))
                .timeout(TIMEOUT)
                .header("Content-Type", "application/json")
                .header("X-Company-Mcp-Token", serviceToken)
                .header("X-SDLC-Tenant-Id", tenantId)
                .header("X-SDLC-Event-Id", eventId.toString());
        String traceparent = currentTraceparent();
        if (traceparent != null) {
            req.header("traceparent", traceparent);
        }
        return http.send(
                req.POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build(),
                HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    String toJson(Map<String, Object> envelope) {
        return json.writeValueAsString(envelope);
    }

    /** Namen der fehlenden Einstellungen, nie deren Werte. */
    public String missingSettings() {
        StringBuilder missing = new StringBuilder();
        if (eventsUrl.isEmpty()) missing.append("COMPANY_MCP_EVENTS_URL ");
        if (serviceToken.isEmpty()) missing.append("COMPANY_MCP_SERVICE_TOKEN ");
        if (tenantId.isEmpty()) missing.append("COMPANY_MCP_TENANT_ID ");
        return missing.toString().strip();
    }

    static String normalizeEndpoint(String rawUrl) {
        String trimmed = rawUrl.strip().replaceAll("/+$", "");
        return trimmed.endsWith(EVENTS_PATH) ? trimmed : trimmed + EVENTS_PATH;
    }
}
