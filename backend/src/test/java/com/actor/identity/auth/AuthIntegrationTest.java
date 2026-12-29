package com.actor.identity.auth;

import com.actor.AbstractIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("docker")
class AuthIntegrationTest extends AbstractIntegrationTest {

    @Test
    void register_createsUserAndTeamAndReturnsToken() {
        Map<String, Object> resp = register("test@example.com", "testuser", "password123");

        assertThat(resp.get("token")).isNotNull();
        assertThat(resp.get("user")).isNotNull();
    }

    @Test
    void register_withDuplicateEmail_returns400() {
        register("dup@example.com", "user1", "password123");
        var resp = restTemplate.exchange(
                baseUrl() + "/auth/register",
                HttpMethod.POST,
                new HttpEntity<>(Map.of("email", "dup@example.com", "username", "user2", "password", "pass")),
                Map.class
        );

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void login_withValidCredentials_returnsToken() {
        register("login@example.com", "loginuser", "password123");
        Map<String, Object> resp = login("login@example.com", "password123");

        assertThat(resp.get("token")).isNotNull();
    }

    @Test
    void login_withWrongPassword_returns401() {
        register("wrongpw@example.com", "pwuser", "password123");
        var resp = restTemplate.exchange(
                baseUrl() + "/auth/login",
                HttpMethod.POST,
                new HttpEntity<>(Map.of("email", "wrongpw@example.com", "password", "badpassword")),
                Map.class
        );

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void login_withUnknownEmail_returns401() {
        var resp = restTemplate.exchange(
                baseUrl() + "/auth/login",
                HttpMethod.POST,
                new HttpEntity<>(Map.of("email", "niemand@example.com", "password", "password123")),
                Map.class
        );

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void authenticatedRequest_succeeds() {
        Map<String, Object> auth = register("authme@example.com", "authuser", "password123");
        String token = (String) auth.get("token");

        Map<String, Object> me = get("/users/me", token, Map.class);

        assertThat(me.get("email")).isEqualTo("authme@example.com");
        assertThat(me.get("username")).isEqualTo("authuser");
    }

    @Test
    void unauthenticatedRequest_returns403() {
        var resp = restTemplate.exchange(
                baseUrl() + "/users/me",
                HttpMethod.GET,
                HttpEntity.EMPTY,
                String.class
        );

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void logout_invalidatesToken() {
        Map<String, Object> auth = register("logout@example.com", "logoutuser", "password123");
        String token = (String) auth.get("token");

        restTemplate.exchange(
                baseUrl() + "/auth/logout",
                HttpMethod.POST,
                new HttpEntity<>(null, authHeaders(token)),
                Map.class
        );

        var resp = restTemplate.exchange(
                baseUrl() + "/users/me",
                HttpMethod.GET,
                new HttpEntity<>(authHeaders(token)),
                String.class
        );
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }
}