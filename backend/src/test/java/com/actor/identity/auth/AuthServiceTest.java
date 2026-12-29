package com.actor.identity.auth;

import com.actor.identity.user.User;
import com.actor.identity.user.UserRepository;
import com.actor.identity.user.UserRole;
import com.actor.shared.exception.InvalidCredentialsException;
import com.actor.shared.security.JwtService;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import com.actor.work.backlog.Backlog;
import com.actor.work.backlog.BacklogRepository;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UserRepository userRepository;
    @Mock TeamRepository teamRepository;
    @Mock BacklogRepository backlogRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtService jwtService;
    @Mock org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;
    @Mock Claims claims;

    AuthService authService;

    UUID userId = UUID.randomUUID();
    UUID teamId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, teamRepository, backlogRepository,
                passwordEncoder, jwtService, jdbcTemplate);

        // Default claim stub — expiry far in the future
        lenient().when(claims.getExpiration()).thenReturn(Date.from(Instant.now().plusSeconds(3600)));
        lenient().when(jwtService.generateToken(any(), anyString(), any(), any())).thenReturn("mock-token");
        lenient().when(jwtService.parseToken(anyString())).thenReturn(claims);
    }

    // ── register ──────────────────────────────────────────────────────────────

    @Test
    void register_createsUserAndTeamAndReturnsToken() {
        // Arrange
        when(userRepository.existsByEmail("new@actor.dev")).thenReturn(false);

        User savedUser = buildUser(userId, "new@actor.dev", "alice");
        Team savedTeam = buildTeam(teamId, "alice's Team");

        when(passwordEncoder.encode(anyString())).thenReturn("hashed-pw");
        when(userRepository.save(any(User.class))).thenReturn(savedUser);
        when(userRepository.saveAndFlush(any(User.class))).thenReturn(savedUser);
        when(teamRepository.save(any(Team.class))).thenReturn(savedTeam);
        when(backlogRepository.save(any(Backlog.class))).thenReturn(new Backlog());
        when(teamRepository.findByMembersId(userId)).thenReturn(List.of(savedTeam));

        RegisterRequest req = new RegisterRequest("new@actor.dev", "password123", "alice");

        // Act
        AuthResponse response = authService.register(req);

        // Assert
        assertThat(response.token()).isEqualTo("mock-token");
        assertThat(response.user().email()).isEqualTo("new@actor.dev");
        verify(teamRepository).save(any(Team.class));
        verify(backlogRepository).save(any(Backlog.class));
        verify(jwtService).generateToken(eq(userId), eq("new@actor.dev"), any(), any());
        // Gruender wird TEAM_ADMIN seines eigenen Teams (TD-3/TD-4)
        verify(jdbcTemplate).update(contains("team_role = 'TEAM_ADMIN'"), eq(userId), eq(teamId));
    }

    @Test
    void register_throwsWhenEmailAlreadyExists() {
        // Arrange
        when(userRepository.existsByEmail("existing@actor.dev")).thenReturn(true);

        RegisterRequest req = new RegisterRequest("existing@actor.dev", "password123", "bob");

        // Act & Assert
        assertThatThrownBy(() -> authService.register(req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Email already registered");
    }

    // ── login ─────────────────────────────────────────────────────────────────

    @Test
    void login_returnsTokenForValidCredentials() {
        // Arrange
        User user = buildUser(userId, "login@actor.dev", "alice");
        user.setPasswordHash("hashed-pw");
        when(userRepository.findByEmail("login@actor.dev")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hashed-pw")).thenReturn(true);
        when(teamRepository.findByMembersId(userId)).thenReturn(List.of());

        LoginRequest req = new LoginRequest("login@actor.dev", "password123");

        // Act
        AuthResponse response = authService.login(req);

        // Assert
        assertThat(response.token()).isEqualTo("mock-token");
        assertThat(response.user().email()).isEqualTo("login@actor.dev");
    }

    @Test
    void login_throwsInvalidCredentialsForUnknownEmail() {
        // Arrange
        when(userRepository.findByEmail("ghost@actor.dev")).thenReturn(Optional.empty());

        LoginRequest req = new LoginRequest("ghost@actor.dev", "anything");

        // Act & Assert
        assertThatThrownBy(() -> authService.login(req))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void login_throwsInvalidCredentialsForWrongPassword() {
        // Arrange
        User user = buildUser(userId, "pw@actor.dev", "alice");
        user.setPasswordHash("hashed-pw");
        when(userRepository.findByEmail("pw@actor.dev")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrongpassword", "hashed-pw")).thenReturn(false);

        LoginRequest req = new LoginRequest("pw@actor.dev", "wrongpassword");

        // Act & Assert
        assertThatThrownBy(() -> authService.login(req))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    // ── logout / blocklist ────────────────────────────────────────────────────

    @Test
    void logout_andIsTokenBlocked_detectsBlockedToken() {
        // Arrange — parseToken returns claims with future expiry (set up in @BeforeEach)
        String token = "valid-token-string";

        // Act
        authService.logout(token);

        // Assert
        assertThat(authService.isTokenBlocked(token)).isTrue();
    }

    @Test
    void logout_withBearerPrefix_stripsAndBlocksToken() {
        // Arrange
        String rawToken = "actual-token-value";
        String bearerToken = "Bearer " + rawToken;

        // Act
        authService.logout(bearerToken);

        // Assert
        assertThat(authService.isTokenBlocked(rawToken)).isTrue();
        assertThat(authService.isTokenBlocked(bearerToken)).isFalse();
    }

    @Test
    void isTokenBlocked_returnsFalseForUnblockedToken() {
        // Arrange & Act & Assert
        assertThat(authService.isTokenBlocked("never-blocked-token")).isFalse();
    }

    @Test
    void logout_withNullToken_doesNotThrow() {
        // Act & Assert — should not throw
        authService.logout(null);
    }

    // ── cleanExpiredBlocklistEntries ──────────────────────────────────────────

    @Test
    void cleanExpiredBlocklistEntries_removesExpiredEntries() {
        // Arrange — block a token with an expiry that is already in the past
        String expiredToken = "expired-token";
        Claims expiredClaims = mock(Claims.class);
        when(expiredClaims.getExpiration()).thenReturn(Date.from(Instant.now().minusSeconds(60)));
        when(jwtService.parseToken(expiredToken)).thenReturn(expiredClaims);

        authService.logout(expiredToken);
        assertThat(authService.isTokenBlocked(expiredToken)).isTrue();

        // Act
        authService.cleanExpiredBlocklistEntries();

        // Assert
        assertThat(authService.isTokenBlocked(expiredToken)).isFalse();
    }

    @Test
    void cleanExpiredBlocklistEntries_keepsNonExpiredEntries() {
        // Arrange — block a token with a future expiry (default mock from @BeforeEach)
        String activeToken = "active-token";
        authService.logout(activeToken);
        assertThat(authService.isTokenBlocked(activeToken)).isTrue();

        // Act
        authService.cleanExpiredBlocklistEntries();

        // Assert
        assertThat(authService.isTokenBlocked(activeToken)).isTrue();
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private User buildUser(UUID id, String email, String username) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setUsername(username);
        user.setRole(UserRole.USER);
        return user;
    }

    private Team buildTeam(UUID id, String name) {
        Team team = new Team();
        team.setId(id);
        team.setName(name);
        return team;
    }
}
