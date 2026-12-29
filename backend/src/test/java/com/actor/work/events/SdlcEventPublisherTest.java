package com.actor.work.events;

import com.actor.work.task.TaskColumn;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SdlcEventPublisherTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-11-25T20:00:00Z"), ZoneOffset.UTC);

    @Test
    void publishesAllFourLifecycleEventsAsValidSdlcEventEnvelopes() throws Exception {
        List<JsonNode> received = new ArrayList<>();
        AtomicReference<String> tokenHeader = new AtomicReference<>();
        AtomicReference<String> tenantHeader = new AtomicReference<>();

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/events", exchange -> {
            tokenHeader.set(exchange.getRequestHeaders().getFirst("X-Company-Mcp-Token"));
            tenantHeader.set(exchange.getRequestHeaders().getFirst("X-SDLC-Tenant-Id"));
            String raw = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            received.add(JSON.readTree(raw));
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
            SdlcEventPublisher publisher = new SdlcEventPublisher(
                    JSON, emptyTracer(), HttpClient.newHttpClient(), FIXED_CLOCK,
                    baseUrl, "mcp-secret", "a1a1a1a1-0000-4000-8000-000000000001", "actor-test");

            UUID taskId = UUID.randomUUID();
            assertThat(publisher.publishTaskCreated(taskId, "Passwort-Reset", TaskColumn.CODER)).isEqualTo("sent");
            assertThat(publisher.publishReviewFeedback(taskId, "F-001", "accepted", "review@example.org")).isEqualTo("sent");
            assertThat(publisher.publishMergeApproved(taskId, "9f2c4a1b", "freigabe@example.org")).isEqualTo("sent");
            assertThat(publisher.publishTaskDone(taskId, List.of("a1b2c3d"), "9f2c4a1b")).isEqualTo("sent");

            assertThat(tokenHeader.get()).isEqualTo("mcp-secret");
            assertThat(tenantHeader.get()).isEqualTo("a1a1a1a1-0000-4000-8000-000000000001");
            assertThat(received).hasSize(4);

            JsonNode created = received.get(0);
            assertThat(created.get("event_type").asString()).isEqualTo("task.created");
            assertThat(created.get("source").get("system").asString()).isEqualTo("actor");
            assertThat(created.get("payload").get("task_ref").asString()).isEqualTo(taskId.toString());
            assertThat(created.get("payload").get("column").asString()).isEqualTo("CODER");

            JsonNode feedback = received.get(1);
            assertThat(feedback.get("event_type").asString()).isEqualTo("review.feedback");
            assertThat(feedback.get("payload").get("id").asString()).isEqualTo("F-001");
            assertThat(feedback.get("payload").get("decision").asString()).isEqualTo("accepted");
            assertThat(feedback.get("payload").get("by").asString()).isEqualTo("review@example.org");

            JsonNode mergeApproved = received.get(2);
            assertThat(mergeApproved.get("event_type").asString()).isEqualTo("merge.approved");
            assertThat(mergeApproved.get("payload").get("merge_commit").asString()).isEqualTo("9f2c4a1b");
            assertThat(mergeApproved.get("payload").get("approved_by").asString()).isEqualTo("freigabe@example.org");

            JsonNode done = received.get(3);
            assertThat(done.get("event_type").asString()).isEqualTo("task.done");
            assertThat(done.get("payload").get("merge_commit").asString()).isEqualTo("9f2c4a1b");
            assertThat(done.get("payload").get("commits").get(0).asString()).isEqualTo("a1b2c3d");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void skipsWhenUnconfiguredWithoutNetworkCalls() throws Exception {
        AtomicInteger hits = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/events", exchange -> {
            hits.incrementAndGet();
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        try {
            SdlcEventPublisher publisher = new SdlcEventPublisher(
                    JSON, emptyTracer(), HttpClient.newHttpClient(), FIXED_CLOCK,
                    "http://127.0.0.1:" + server.getAddress().getPort(), "", "tenant-id", "actor-test");

            assertThat(publisher.publishTaskCreated(UUID.randomUUID(), "Test", TaskColumn.CODER)).isEqualTo("skipped");
            assertThat(hits.get()).isZero();
        } finally {
            server.stop(0);
        }
    }

    @Test
    void returnsFailedOnServerErrorAndNormalizesUrl() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/events", exchange -> {
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });
        server.start();
        try {
            SdlcEventPublisher publisher = new SdlcEventPublisher(
                    JSON, emptyTracer(), HttpClient.newHttpClient(), FIXED_CLOCK,
                    "http://127.0.0.1:" + server.getAddress().getPort(), "secret", "tenant-id", "actor-test");

            assertThat(publisher.publishTaskDone(UUID.randomUUID(), List.of(), null)).isEqualTo("failed");
            assertThat(SdlcEventPublisher.normalizeEndpoint("http://mcp:8080/"))
                    .isEqualTo("http://mcp:8080/api/v1/events");
            assertThat(SdlcEventPublisher.normalizeEndpoint("http://mcp:8080/api/v1/events/"))
                    .isEqualTo("http://mcp:8080/api/v1/events");
        } finally {
            server.stop(0);
        }
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<io.micrometer.tracing.Tracer> emptyTracer() {
        ObjectProvider<io.micrometer.tracing.Tracer> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);
        return provider;
    }
}
