package com.actor.collaboration.invitation;

import com.actor.identity.auth.AuthResponse;
import com.actor.identity.user.User;
import com.actor.identity.user.UserDto;
import com.actor.identity.user.UserRepository;
import com.actor.identity.user.UserRole;
import com.actor.shared.exception.InvalidCredentialsException;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.security.JwtService;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import com.actor.team.TeamRole;
import com.actor.work.backlog.BacklogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class InvitationService {

    private static final Logger log = LoggerFactory.getLogger(InvitationService.class);

    private final InvitationRepository invitationRepository;
    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JavaMailSender mailSender;

    @Value("${actor.app.deep-link-base:actor://invite}")
    private String deepLinkBase;

    @Value("${spring.mail.username:}")
    private String mailFrom;

    public InvitationService(InvitationRepository invitationRepository,
                             TeamRepository teamRepository,
                             UserRepository userRepository,
                             JdbcTemplate jdbcTemplate,
                             PasswordEncoder passwordEncoder,
                             JwtService jwtService,
                             JavaMailSender mailSender) {
        this.invitationRepository = invitationRepository;
        this.teamRepository = teamRepository;
        this.userRepository = userRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.mailSender = mailSender;
    }

    @Transactional
    public InvitationDto create(UUID teamId, UUID inviterId, CreateInvitationRequest req) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
        User inviter = userRepository.findById(inviterId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (invitationRepository.existsByTeamIdAndEmailAndAcceptedAtIsNull(teamId, req.email())) {
            throw new IllegalArgumentException("Es gibt bereits eine offene Einladung für diese E-Mail-Adresse.");
        }

        TeamInvitation invitation = new TeamInvitation();
        invitation.setTeam(team);
        invitation.setInvitedBy(inviter);
        invitation.setEmail(req.email());
        invitation.setName(req.name());
        invitation.setTeamRole(req.teamRole());
        invitation = invitationRepository.save(invitation);

        sendInvitationEmail(invitation, team.getName(), inviter.getUsername());

        return toDto(invitation);
    }

    @Transactional(readOnly = true)
    public InvitationDto getByToken(UUID token) {
        TeamInvitation inv = invitationRepository.findByToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Einladung nicht gefunden"));
        return toDto(inv);
    }

    @Transactional
    public AuthResponse accept(UUID token, AcceptInvitationRequest req) {
        TeamInvitation inv = invitationRepository.findByToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Einladung nicht gefunden"));

        if (inv.isExpired()) {
            throw new IllegalArgumentException("Dieser Einladungslink ist abgelaufen oder wurde bereits verwendet.");
        }

        Team team = inv.getTeam();
        // Der Link allein darf nicht in ein bestehendes Konto führen: Dessen Passwort muss stimmen.
        var existing = userRepository.findByEmail(inv.getEmail());
        if (existing.isPresent() && !passwordEncoder.matches(req.password(), existing.get().getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        User user = existing.orElseGet(() -> {
            User newUser = new User();
            newUser.setEmail(inv.getEmail());
            newUser.setUsername(inv.getName());
            newUser.setPasswordHash(passwordEncoder.encode(req.password()));
            newUser.setRole(UserRole.USER);
            return userRepository.save(newUser);
        });

        boolean alreadyMember = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_team_membership WHERE user_id = ? AND team_id = ?",
                Integer.class, user.getId(), team.getId()
        ) > 0;

        if (!alreadyMember) {
            user.getTeams().add(team);
            userRepository.save(user);
            boolean canUploadTeam = inv.getTeamRole() == TeamRole.PRODUCT_OWNER
                    || inv.getTeamRole() == TeamRole.SCRUM_MASTER;
            jdbcTemplate.update(
                    "UPDATE user_team_membership SET team_role = ?, can_upload_team = ? WHERE user_id = ? AND team_id = ?",
                    inv.getTeamRole().name(), canUploadTeam, user.getId(), team.getId()
            );
        }

        inv.setAcceptedAt(java.time.Instant.now());
        invitationRepository.save(inv);

        List<UUID> teamIds = teamRepository.findByMembersId(user.getId())
                .stream().map(Team::getId).toList();
        String jwt = jwtService.generateToken(user.getId(), user.getEmail(), user.getRole(), teamIds);

        boolean hasLlmKey = user.getOpenrouterApiKey() != null && !user.getOpenrouterApiKey().isBlank();
        UserDto userDto = new UserDto(user.getId(), user.getEmail(), user.getUsername(), user.getRole(), user.getLogoUrl(), hasLlmKey, user.getLlmModel(), user.getLlmBaseUrl());
        return new AuthResponse(jwt, userDto);
    }

    private void sendInvitationEmail(TeamInvitation inv, String teamName, String inviterName) {
        String link = deepLinkBase + "/" + inv.getToken();
        String from = mailFrom.isBlank() ? "noreply@actor.app" : mailFrom;
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(from);
            msg.setTo(inv.getEmail());
            msg.setSubject("Einladung zu Team \"" + teamName + "\" in ACTOR");
            msg.setText(
                "Hallo " + inv.getName() + ",\n\n" +
                inviterName + " hat dich als " + inv.getTeamRole().name().replace("_", " ") +
                " zu \"" + teamName + "\" eingeladen.\n\n" +
                "Klicke auf den folgenden Link, um dein Konto zu aktivieren:\n" +
                link + "\n\n" +
                "Der Link ist 7 Tage gueltig.\n\n" +
                "Falls du diese E-Mail nicht erwartet hast, kannst du sie ignorieren.\n\n" +
                "– Das ACTOR-Team"
            );
            mailSender.send(msg);
        } catch (Exception e) {
            log.warn("E-Mail konnte nicht gesendet werden an {}: {}", inv.getEmail(), e.getMessage());
        }
    }

    private InvitationDto toDto(TeamInvitation inv) {
        String inviterName = inv.getInvitedBy() != null ? inv.getInvitedBy().getUsername() : "ACTOR";
        return new InvitationDto(
                inv.getId(),
                inv.getTeam().getName(),
                inviterName,
                inv.getEmail(),
                inv.getTeamRole(),
                inv.isExpired(),
                inv.getExpiresAt(),
                userRepository.existsByEmail(inv.getEmail())
        );
    }
}
