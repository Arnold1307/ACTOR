package com.actor.work.events;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * WS-25 A-4 / T8: Health-Anzeige „sdlcEvents“. Ist company-mcp nicht konfiguriert, meldet der Indikator
 * DOWN mit den Namen der fehlenden Einstellungen. Der Zähler nicht zugestellter Ereignisse steht als Detail
 * dabei. Die Readiness-Probe bleibt davon unberührt, weil der Indikator nicht zur Readiness-Gruppe gehört.
 */
@Component("sdlcEvents")
public class SdlcEventHealthIndicator implements HealthIndicator {

    private final SdlcEventPublisher publisher;

    public SdlcEventHealthIndicator(SdlcEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public Health health() {
        Health.Builder builder = publisher.configured()
                ? Health.up()
                : Health.down().withDetail("missing", publisher.missingSettings());
        return builder.withDetail("undelivered", publisher.undeliveredCount()).build();
    }
}
