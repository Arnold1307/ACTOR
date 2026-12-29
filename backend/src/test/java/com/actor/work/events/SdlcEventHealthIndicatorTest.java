package com.actor.work.events;

import com.actor.work.task.TaskColumn;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** WS-25 T8 / AK-4: sdlcEvents ist DOWN mit den fehlenden Einstellungsnamen, solange nichts konfiguriert ist. */
class SdlcEventHealthIndicatorTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-13T10:00:00Z"), ZoneOffset.UTC);

    @Test
    void reportsDownWithMissingSettingNamesAndCountsUndeliveredEvents() {
        SdlcEventPublisher publisher = new SdlcEventPublisher(
                JSON, emptyTracer(), HttpClient.newHttpClient(), CLOCK, "", "", "", "actor-test");
        SdlcEventHealthIndicator indicator = new SdlcEventHealthIndicator(publisher);

        publisher.publishTaskCreated(UUID.randomUUID(), "Passwort-Reset", TaskColumn.CODER);

        Health health = indicator.health();
        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails())
                .containsEntry("missing", "COMPANY_MCP_EVENTS_URL COMPANY_MCP_SERVICE_TOKEN COMPANY_MCP_TENANT_ID")
                .containsEntry("undelivered", 1L);
    }

    @Test
    void reportsUpWhenFullyConfigured() {
        SdlcEventPublisher publisher = new SdlcEventPublisher(
                JSON, emptyTracer(), HttpClient.newHttpClient(), CLOCK,
                "http://127.0.0.1:9", "mcp-secret", "a1a1a1a1-0000-4000-8000-000000000001", "actor-test");

        Health health = new SdlcEventHealthIndicator(publisher).health();

        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsEntry("undelivered", 0L);
        assertThat(health.getDetails()).doesNotContainKey("missing");
    }

    private static ObjectProvider<io.micrometer.tracing.Tracer> emptyTracer() {
        @SuppressWarnings("unchecked")
        ObjectProvider<io.micrometer.tracing.Tracer> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);
        return provider;
    }
}
