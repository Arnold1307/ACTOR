package com.actor.identity.auth;

import com.actor.work.backlog.Backlog;
import com.actor.team.Team;
import com.actor.identity.user.User;
import com.actor.identity.user.UserRole;
import com.actor.identity.auth.AuthResponse;
import com.actor.identity.auth.LoginRequest;
import com.actor.identity.auth.RegisterRequest;
import com.actor.identity.auth.SetupRequest;
import com.actor.identity.user.UserDto;
import com.actor.shared.exception.InvalidCredentialsException;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.work.backlog.BacklogRepository;
import com.actor.team.TeamRepository;
import com.actor.identity.user.UserRepository;
import com.actor.shared.security.JwtService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.scheduling.annotation.Scheduled;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final BacklogRepository backlogRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JdbcTemplate jdbcTemplate;
    /** token → expiry; cleaned up every 15 minutes to avoid unbounded growth */
    private final ConcurrentHashMap<String, Instant> tokenBlocklist = new ConcurrentHashMap<>();

    public AuthService(UserRepository userRepository, TeamRepository teamRepository,
                       BacklogRepository backlogRepository, PasswordEncoder passwordEncoder,
                       JwtService jwtService, JdbcTemplate jdbcTemplate) {
        this.userRepository = userRepository;
        this.teamRepository = teamRepository;
        this.backlogRepository = backlogRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (userRepository.existsByEmail(req.email())) {
            throw new IllegalArgumentException("Email already registered");
        }

        User user = new User();
        user.setEmail(req.email());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setUsername(req.username());
        user.setRole(UserRole.USER);
        user = userRepository.save(user);

        Team team = new Team();
        team.setName(req.username() + "'s Team");
        team = teamRepository.save(team);

        Backlog backlog = new Backlog();
        backlog.setTeam(team);
        backlogRepository.save(backlog);

        // Owning side of ManyToMany — writes to user_team_membership
        user.getTeams().add(team);
        userRepository.saveAndFlush(user);

        // Der Gruender ist TEAM_ADMIN seines eigenen Teams — identisch zu
        // TeamService.create(). Ohne team_role/Upload-Flags kann er weder Mitglieder
        // hinzufuegen (isTeamAdmin) noch Team-Dokumente anlegen (requireScopePermission)
        // — TD-3/TD-4. saveAndFlush, damit die Membership-Zeile fuer das native
        // UPDATE sichtbar ist.
        jdbcTemplate.update(
            "UPDATE user_team_membership SET team_role = 'TEAM_ADMIN', " +
            "can_upload_company = true, can_upload_team = true WHERE user_id = ? AND team_id = ?",
            user.getId(), team.getId()
        );

        return buildAuthResponse(user);
    }

    public AuthResponse login(LoginRequest req) {
        User user = userRepository.findByEmail(req.email())
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        return buildAuthResponse(user);
    }

    public void logout(String token) {
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }
        if (token == null) return;
        try {
            Instant expiry = jwtService.parseToken(token).getExpiration().toInstant();
            tokenBlocklist.put(token, expiry);
        } catch (Exception e) {
            // Invalid token — block it with a short TTL so it's cleaned up quickly
            tokenBlocklist.put(token, Instant.now().plusSeconds(60));
        }
    }

    public boolean isTokenBlocked(String token) {
        return tokenBlocklist.containsKey(token);
    }

    @Scheduled(fixedDelay = 15 * 60 * 1000)
    public void cleanExpiredBlocklistEntries() {
        Instant now = Instant.now();
        int before = tokenBlocklist.size();
        tokenBlocklist.entrySet().removeIf(e -> e.getValue().isBefore(now));
        int removed = before - tokenBlocklist.size();
        if (removed > 0) log.debug("JWT blocklist cleanup: removed {} expired entries", removed);
    }

    @Transactional
    public AuthResponse setupAdmin(SetupRequest req) {
        if (userRepository.existsByRole(UserRole.ADMIN)) {
            throw new IllegalStateException("Admin already exists");
        }
        if (userRepository.existsByEmail(req.email())) {
            throw new IllegalArgumentException("Email already registered");
        }
        User user = new User();
        user.setEmail(req.email());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setUsername(req.username());
        user.setRole(UserRole.ADMIN);
        user = userRepository.save(user);
        return buildAuthResponse(user);
    }

    public UserDto me(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return toUserDto(user);
    }

    private AuthResponse buildAuthResponse(User user) {
        var teamIds = teamRepository.findByMembersId(user.getId())
                .stream().map(Team::getId).toList();
        String token = jwtService.generateToken(user.getId(), user.getEmail(), user.getRole(), teamIds);
        return new AuthResponse(token, toUserDto(user));
    }

    private UserDto toUserDto(User user) {
        boolean hasLlmKey = user.getOpenrouterApiKey() != null && !user.getOpenrouterApiKey().isBlank();
        return new UserDto(user.getId(), user.getEmail(), user.getUsername(), user.getRole(), user.getLogoUrl(), hasLlmKey, user.getLlmModel(), user.getLlmBaseUrl());
    }
}
