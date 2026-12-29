package com.actor.shared.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/**
 * Verhindert den Start im Produktionsprofil ({@code prod}/{@code production}) mit leerem
 * oder unveraendertem Standard-Datenbankpasswort ({@code changeme}).
 */
@Component
public class DatabasePasswordGuard {

    static final String DEFAULT_DEV_PASSWORD = "changeme";

    private final Environment environment;
    private final String datasourcePassword;

    public DatabasePasswordGuard(
            Environment environment,
            @Value("${spring.datasource.password:}") String datasourcePassword) {
        this.environment = environment;
        this.datasourcePassword = datasourcePassword;
    }

    @PostConstruct
    public void verify() {
        if (!environment.acceptsProfiles(Profiles.of("prod", "production"))) {
            return;
        }
        String trimmed = datasourcePassword == null ? "" : datasourcePassword.trim();
        if (trimmed.isEmpty() || DEFAULT_DEV_PASSWORD.equalsIgnoreCase(trimmed)) {
            throw new IllegalStateException(
                    "Produktionsbetrieb (prod) verbietet ein leeres DB_PASSWORD oder den Standardwert 'changeme'.");
        }
    }
}
