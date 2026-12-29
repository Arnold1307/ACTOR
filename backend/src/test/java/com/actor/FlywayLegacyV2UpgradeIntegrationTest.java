package com.actor;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.DriverManager;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("docker")
class FlywayLegacyV2UpgradeIntegrationTest {

    @Test
    void startsAfterRepairOfLegacyV2HistoryWithoutV2MigrationFile() throws Exception {
        try (PostgreSQLContainer postgres = new PostgreSQLContainer("pgvector/pgvector:pg16")) {
            postgres.start();

            Flyway.configure()
                    .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                    .locations("filesystem:src/main/resources/db/migration")
                    // Legacy databases stopped after V1 + V2 (demo seed); V3+ must still apply on top.
                    .target("1")
                    .load()
                    .migrate();

            try (var connection = DriverManager.getConnection(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
                 Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        INSERT INTO flyway_schema_history
                            (installed_rank, version, description, type, script, checksum, installed_by, execution_time, success)
                        VALUES (2, '2', 'Demo Seed', 'SQL', 'V2__demo_seed.sql', NULL, 'upgrade-test', 0, TRUE)
                        """);
            }

            var flyway = Flyway.configure()
                    .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                    .locations("filesystem:src/main/resources/db/migration")
                    .ignoreMigrationPatterns("versioned:missing")
                    .load();
            var missingMigration = java.util.Arrays.stream(flyway.info().all())
                    .filter(info -> "2".equals(info.getVersion().getVersion()))
                    .findFirst()
                    .orElseThrow();
            assertTrue(missingMigration.getState().isApplied(),
                    "legacy V2 should appear as applied, state=" + missingMigration.getState());
            // Flyway 12 still rejects this missing versioned entry on migrate/validate.
            // Its supported repair path removes the obsolete history row before app startup.
            flyway.repair();
            flyway.migrate();

            try (ConfigurableApplicationContext context = new SpringApplicationBuilder(ActorApplication.class)
                    .run(
                            "--spring.profiles.active=",
                            "--spring.flyway.locations=classpath:db/migration",
                            "--spring.datasource.url=" + postgres.getJdbcUrl(),
                            "--spring.datasource.username=" + postgres.getUsername(),
                            "--spring.datasource.password=" + postgres.getPassword(),
                            "--actor.security.jwt-secret=actor-test-jwt-secret-at-least-256-bits-long",
                            "--actor.security.encryption-key=0000000000000000000000000000000000000000000000000000000000000000",
                            "--actor.llm.openai-api-key=",
                            "--server.port=0")) {
                assertTrue(context.isActive(), "application context should start against the legacy V2 database");
            }
        }
    }
}
