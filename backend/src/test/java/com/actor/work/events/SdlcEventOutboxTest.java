package com.actor.work.events;

import com.actor.AbstractIntegrationTest;
import com.actor.work.task.TaskColumn;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * WS-25 T4 / AK-1: Ist company-mcp nicht erreichbar, bleibt das Ereignis in der Outbox und wird
 * später mit derselben event_id genau einmal zugestellt. Fachliche Rollbacks erzeugen kein Ereignis.
 */
class SdlcEventOutboxTest extends AbstractIntegrationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-13T10:00:00Z"), ZoneOffset.UTC);

    @Autowired
    private JdbcClient db;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private HttpServer server;
    private final List<String> receivedEventIds = new CopyOnWriteArrayList<>();
    private final AtomicInteger statusToAnswer = new AtomicInteger(200);
    private SdlcEventPublisher publisher;
    private SdlcEventOutbox outbox;

    @BeforeEach
    void setUp() throws Exception {
        db.sql("DELETE FROM sdlc_event_outbox").update();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/events", exchange -> {
            receivedEventIds.add(exchange.getRequestHeaders().getFirst("X-SDLC-Event-Id"));
            exchange.sendResponseHeaders(statusToAnswer.get(), -1);
            exchange.close();
        });
        server.start();
        publisher = new SdlcEventPublisher(
                JSON, emptyTracer(), HttpClient.newHttpClient(), CLOCK,
                "http://127.0.0.1:" + server.getAddress().getPort(), "mcp-secret",
                "a1a1a1a1-0000-4000-8000-000000000001", "actor-test");
        outbox = new SdlcEventOutbox(db, transactionManager, publisher);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void retriesWithSameEventIdUntilReceiverAcceptsOnce() {
        statusToAnswer.set(503);
        UUID eventId = outbox.enqueueTaskCreated(UUID.randomUUID(), "Passwort-Reset", TaskColumn.CODER);

        assertThat(outbox.relayBatch()).isEqualTo(1);
        assertThat(statusOf(eventId)).isEqualTo("PENDING");
        assertThat(attemptsOf(eventId)).isEqualTo(1);

        // Backoff abwarten: Fälligkeit in die Vergangenheit setzen, statt zu schlafen.
        db.sql("UPDATE sdlc_event_outbox SET next_attempt_at = now() - interval '1 second'").update();
        statusToAnswer.set(201);

        assertThat(outbox.relayBatch()).isEqualTo(1);
        assertThat(statusOf(eventId)).isEqualTo("DELIVERED");
        assertThat(receivedEventIds).containsExactly(eventId.toString(), eventId.toString());
        assertThat(outbox.relayBatch()).isZero();
        assertThat(receivedEventIds).hasSize(2);
    }

    @Test
    void permanentClientErrorRejectsWithoutRetry() {
        statusToAnswer.set(400);
        UUID eventId = outbox.enqueueMergeApproved(UUID.randomUUID(), "9f2c4a1b", "freigabe@example.org");

        outbox.relayBatch();

        assertThat(statusOf(eventId)).isEqualTo("REJECTED");
        assertThat(publisher.undeliveredCount()).isEqualTo(1);
        assertThat(receivedEventIds).hasSize(1);
    }

    @Test
    void stagesNothingWithoutConfiguration() {
        SdlcEventPublisher unconfigured = new SdlcEventPublisher(
                JSON, emptyTracer(), HttpClient.newHttpClient(), CLOCK, "", "", "", "actor-test");
        SdlcEventOutbox unconfiguredOutbox = new SdlcEventOutbox(db, transactionManager, unconfigured);

        UUID eventId = unconfiguredOutbox.enqueueTaskDone(UUID.randomUUID(), List.of("a1b2c3d"), null);

        assertThat(unconfiguredOutbox.relayBatch()).isZero();
        assertThat(statusOf(eventId)).isEqualTo("PENDING");
        assertThat(receivedEventIds).isEmpty();
    }

    @Test
    void rolledBackBusinessChangeLeavesNoEvent() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(status -> {
            outbox.enqueueReviewFeedback(UUID.randomUUID(), "F-001", "accepted", "review@example.org");
            status.setRollbackOnly();
        });

        Long count = db.sql("SELECT count(*) FROM sdlc_event_outbox").query(Long.class).single();
        assertThat(count).isZero();
    }

    private String statusOf(UUID eventId) {
        return db.sql("SELECT status FROM sdlc_event_outbox WHERE event_id = :id")
                .param("id", eventId).query(String.class).single();
    }

    private int attemptsOf(UUID eventId) {
        return db.sql("SELECT attempts FROM sdlc_event_outbox WHERE event_id = :id")
                .param("id", eventId).query(Integer.class).single();
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<io.micrometer.tracing.Tracer> emptyTracer() {
        ObjectProvider<io.micrometer.tracing.Tracer> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);
        return provider;
    }
}
