package com.actor.work.events;

import com.actor.work.task.TaskColumn;
import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import com.sun.net.httpserver.HttpServer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * WS-25 T6 / AK-3: Die ACTOR-Sender erzeugen Umschlag und Payload so, dass beides gegen die
 * Schemas des gepinnten Vertragspakets (sdlc-contracts 2.2.0, Classpath) gültig ist.
 * Ein unbekanntes Payload-Feld wird abgelehnt, und die Meldung nennt das Feld.
 */
class SdlcEventSchemaContractTest {

    private static final String EVENT_SCHEMA = "sdlc-contracts/schemas/sdlc-event-v1.schema.json";
    private static final String PAYLOAD_PREFIX = "sdlc-contracts/schemas/payloads/";
    private static final Map<String, String> PAYLOAD_SCHEMA_BY_TYPE = Map.of(
            "task.created", "task-created",
            "task.done", "task-done",
            "review.feedback", "review-feedback",
            "merge.approved", "merge-approved");
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final ObjectMapper JSON2 = new ObjectMapper();
    private static final SchemaRegistry REGISTRY = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-13T10:00:00Z"), ZoneOffset.UTC);

    @Test
    void everySenderEventMatchesEnvelopeAndPayloadContract() throws Exception {
        List<String> bodies = captureAllFourEvents();

        assertThat(bodies).hasSize(4);
        for (String raw : bodies) {
            JsonNode envelope = JSON2.readTree(raw);
            String type = envelope.get("event_type").asText();
            assertThat(validate(EVENT_SCHEMA, raw)).as("Umschlag " + type).isEmpty();
            assertThat(validate(payloadSchema(type), envelope.get("payload").toString()))
                    .as("Payload " + type).isEmpty();
        }
    }

    @Test
    void unknownPayloadFieldFailsAndNamesEventTypeAndField() throws Exception {
        String raw = captureAllFourEvents().stream()
                .filter(body -> body.contains("\"event_type\":\"review.feedback\""))
                .findFirst()
                .orElseThrow();
        JsonNode envelope = JSON2.readTree(raw);
        ((ObjectNode) envelope.get("payload")).put("unbekanntes_feld", "x");

        List<Error> errors = validate(payloadSchema("review.feedback"), envelope.get("payload").toString());

        assertThat(errors).as("review.feedback mit unbekanntem Feld").isNotEmpty();
        assertThat(errors).anyMatch(e -> e.getMessage().contains("unbekanntes_feld"));
    }

    private static String payloadSchema(String eventType) {
        return PAYLOAD_PREFIX + PAYLOAD_SCHEMA_BY_TYPE.get(eventType) + ".payload.schema.json";
    }

    /** Ruft die echten Publish-Methoden auf und fängt die gesendeten Umschläge ab. */
    private static List<String> captureAllFourEvents() throws Exception {
        List<String> bodies = new ArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/events", exchange -> {
            bodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
            SdlcEventPublisher publisher = new SdlcEventPublisher(
                    JSON, emptyTracer(), HttpClient.newHttpClient(), CLOCK,
                    baseUrl, "mcp-secret", "a1a1a1a1-0000-4000-8000-000000000001", "actor-test");
            UUID taskId = UUID.randomUUID();
            publisher.publishTaskCreated(taskId, "Passwort-Reset", TaskColumn.CODER);
            publisher.publishReviewFeedback(taskId, "F-001", "accepted", "review@example.org");
            publisher.publishMergeApproved(taskId, "9f2c4a1b", "freigabe@example.org");
            publisher.publishTaskDone(taskId, List.of("a1b2c3d"), "9f2c4a1b");
        } finally {
            server.stop(0);
        }
        return bodies;
    }

    private static List<Error> validate(String classpathSchema, String instanceJson) {
        Schema schema = REGISTRY.getSchema(SchemaLocation.of("classpath:" + classpathSchema));
        schema.initializeValidators();
        return schema.validate(instanceJson, InputFormat.JSON,
                ctx -> ctx.executionConfig(c -> c.formatAssertionsEnabled(true)));
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<io.micrometer.tracing.Tracer> emptyTracer() {
        ObjectProvider<io.micrometer.tracing.Tracer> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);
        return provider;
    }
}
