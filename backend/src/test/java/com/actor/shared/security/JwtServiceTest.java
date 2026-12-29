package com.actor.shared.security;

import com.actor.identity.user.UserRole;
import com.actor.shared.config.JwtConfig;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    // 32+ character secret to satisfy the 256-bit requirement
    private static final String TEST_SECRET = "this-is-a-test-secret-32-chars!!";

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        JwtConfig config = new JwtConfig();
        config.setJwtSecret(TEST_SECRET);
        config.setJwtExpiryHours(24);
        jwtService = new JwtService(config);
    }

    @Test
    void generateToken_producesNonNullToken() {
        // Arrange
        UUID userId = UUID.randomUUID();
        List<UUID> teamIds = List.of(UUID.randomUUID(), UUID.randomUUID());

        // Act
        String token = jwtService.generateToken(userId, "user@example.com", UserRole.USER, teamIds);

        // Assert
        assertThat(token).isNotNull().isNotBlank();
    }

    @Test
    void parseToken_extractsCorrectUserId() {
        // Arrange
        UUID userId = UUID.randomUUID();
        String token = jwtService.generateToken(userId, "user@example.com", UserRole.USER, List.of());

        // Act
        Claims claims = jwtService.parseToken(token);

        // Assert
        assertThat(jwtService.getUserId(claims)).isEqualTo(userId);
    }

    @Test
    void parseToken_extractsCorrectEmail() {
        // Arrange
        UUID userId = UUID.randomUUID();
        String email = "hello@actor.dev";
        String token = jwtService.generateToken(userId, email, UserRole.USER, List.of());

        // Act
        Claims claims = jwtService.parseToken(token);

        // Assert
        assertThat(jwtService.getEmail(claims)).isEqualTo(email);
    }

    @Test
    void parseToken_extractsCorrectRole() {
        // Arrange
        UUID userId = UUID.randomUUID();
        String token = jwtService.generateToken(userId, "admin@actor.dev", UserRole.ADMIN, List.of());

        // Act
        Claims claims = jwtService.parseToken(token);

        // Assert
        assertThat(jwtService.getRole(claims)).isEqualTo(UserRole.ADMIN);
    }

    @Test
    void parseToken_extractsCorrectTeamIds() {
        // Arrange
        UUID userId = UUID.randomUUID();
        UUID teamId1 = UUID.randomUUID();
        UUID teamId2 = UUID.randomUUID();
        List<UUID> teamIds = List.of(teamId1, teamId2);
        String token = jwtService.generateToken(userId, "user@actor.dev", UserRole.USER, teamIds);

        // Act
        Claims claims = jwtService.parseToken(token);

        // Assert
        assertThat(jwtService.getTeamIds(claims)).containsExactlyInAnyOrder(teamId1, teamId2);
    }

    @Test
    void isTokenValid_returnsTrueForValidToken() {
        // Arrange
        String token = jwtService.generateToken(UUID.randomUUID(), "valid@actor.dev", UserRole.USER, List.of());

        // Act & Assert
        assertThat(jwtService.isTokenValid(token)).isTrue();
    }

    @Test
    void isTokenValid_returnsFalseForTamperedToken() {
        // Arrange
        String token = jwtService.generateToken(UUID.randomUUID(), "user@actor.dev", UserRole.USER, List.of());
        String tampered = token.substring(0, token.length() - 4) + "xxxx";

        // Act & Assert
        assertThat(jwtService.isTokenValid(tampered)).isFalse();
    }

    @Test
    void isTokenValid_returnsFalseForExpiredToken() {
        // Arrange — use a config with -1h expiry to produce an already-expired token
        JwtConfig expiredConfig = new JwtConfig();
        expiredConfig.setJwtSecret(TEST_SECRET);
        expiredConfig.setJwtExpiryHours(-1);
        JwtService expiredJwtService = new JwtService(expiredConfig);
        String expiredToken = expiredJwtService.generateToken(UUID.randomUUID(), "user@actor.dev", UserRole.USER, List.of());

        // Act & Assert
        assertThat(jwtService.isTokenValid(expiredToken)).isFalse();
    }

    @Test
    void parseToken_throwsForTamperedToken() {
        // Arrange
        String token = jwtService.generateToken(UUID.randomUUID(), "user@actor.dev", UserRole.USER, List.of());
        String tampered = token.substring(0, token.length() - 4) + "xxxx";

        // Act & Assert
        assertThatThrownBy(() -> jwtService.parseToken(tampered))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void generateToken_withEmptyTeamIds_parsesCleanly() {
        // Arrange
        UUID userId = UUID.randomUUID();
        String token = jwtService.generateToken(userId, "solo@actor.dev", UserRole.USER, List.of());

        // Act
        Claims claims = jwtService.parseToken(token);

        // Assert
        assertThat(jwtService.getTeamIds(claims)).isEmpty();
    }
}
