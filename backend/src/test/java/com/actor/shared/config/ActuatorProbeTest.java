package com.actor.shared.config;

import com.actor.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * WS-25 T8 / AK-4: Ohne Ereignis-Konfiguration ist sdlcEvents DOWN, /actuator/health damit 503,
 * die Readiness-Probe bleibt UP und ist anonym erreichbar.
 */
class ActuatorProbeTest extends AbstractIntegrationTest {

    @Test
    void readinessStaysUpWhileEventsAreUnconfigured() {
        ResponseEntity<String> readiness = restTemplate.getForEntity(
                "http://localhost:" + port + "/actuator/health/readiness", String.class);
        assertThat(readiness.getStatusCode().value()).isEqualTo(200);
    }

    @Test
    void overallHealthIsDownWhileEventsAreUnconfigured() {
        ResponseEntity<String> health = restTemplate.getForEntity(
                "http://localhost:" + port + "/actuator/health", String.class);
        assertThat(health.getStatusCode().value()).isEqualTo(503);
    }
}
