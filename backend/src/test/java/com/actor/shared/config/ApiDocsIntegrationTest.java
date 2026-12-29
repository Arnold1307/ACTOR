package com.actor.shared.config;

import com.actor.AbstractIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("docker")
class ApiDocsIntegrationTest extends AbstractIntegrationTest {

    // Ohne das dev-Profil ist die OpenAPI-Ausgabe abgeschaltet. Der Pfad ist ohne Login
    // ohnehin gesperrt (403). Der authentifizierte Aufruf beweist die Abschaltung:
    // er erreicht den Dispatcher, und dort existiert kein Handler mehr (404).
    @Test
    void apiDocs_areDisabledOutsideDevProfile() {
        Map<String, Object> auth = register("apidocs@example.com", "apidocs", "password123");
        String token = (String) auth.get("token");

        var resp = restTemplate.exchange(
                "http://localhost:" + port + "/v3/api-docs",
                HttpMethod.GET,
                new org.springframework.http.HttpEntity<>(authHeaders(token)),
                String.class
        );

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
