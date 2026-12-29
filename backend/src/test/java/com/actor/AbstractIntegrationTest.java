package com.actor;

import org.junit.jupiter.api.BeforeAll;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@Testcontainers
public abstract class AbstractIntegrationTest {

    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("pgvector/pgvector:pg16")
            .withDatabaseName("actor_test")
            .withUsername("test")
            .withPassword("test");

    @LocalServerPort
    protected int port;

    @Autowired
    protected TestRestTemplate restTemplate;

    /**
     * Der Container laeuft fuer die ganze JVM, nicht pro Testklasse: Spring cacht den
     * ApplicationContext ueber alle Subklassen hinweg (der DynamicPropertySource ist
     * identisch), ein stop() nach der ersten Klasse wirft deshalb jede weitere Klasse
     * auf eine tote JDBC-URL — die Requests liefen 30 s in den Timeout. Ryuk
     * (Testcontainers) entfernt den Container am Ende des Laufs.
     */
    @BeforeAll
    static void startContainer() {
        if (!POSTGRES.isRunning()) {
            POSTGRES.start();
        }
    }

    @DynamicPropertySource
    static void configureDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("actor.security.jwt-secret", () -> "actor-test-jwt-secret-at-least-256-bits-long");
        registry.add("actor.security.encryption-key", () -> "0000000000000000000000000000000000000000000000000000000000000000");
        registry.add("actor.llm.openai-api-key", () -> "");
    }

    protected String baseUrl() {
        return "http://localhost:" + port + "/api/v1";
    }

    protected HttpHeaders authHeaders(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    protected <T> T get(String path, String token, Class<T> responseType) {
        return restTemplate.exchange(
                baseUrl() + path,
                org.springframework.http.HttpMethod.GET,
                new HttpEntity<>(authHeaders(token)),
                responseType
        ).getBody();
    }

    protected <T, R> ResponseEntity<R> post(String path, T body, String token, Class<R> responseType) {
        return restTemplate.exchange(
                baseUrl() + path,
                org.springframework.http.HttpMethod.POST,
                new HttpEntity<>(body, token != null ? authHeaders(token) : new HttpHeaders()),
                responseType
        );
    }

    @SuppressWarnings("unchecked")
    protected Map<String, Object> register(String email, String username, String password) {
        var req = Map.of("email", email, "username", username, "password", password);
        return post("/auth/register", req, null, Map.class).getBody();
    }

    @SuppressWarnings("unchecked")
    protected Map<String, Object> login(String email, String password) {
        var req = Map.of("email", email, "password", password);
        return post("/auth/login", req, null, Map.class).getBody();
    }
}
