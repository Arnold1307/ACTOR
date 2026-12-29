package com.actor.team;

import com.actor.work.backlog.Backlog;
import com.actor.team.Team;
import com.actor.identity.user.User;
import com.actor.identity.user.UserRole;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.exception.UnauthorizedException;
import com.actor.work.backlog.BacklogRepository;
import com.actor.team.TeamRepository;
import com.actor.identity.user.UserRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class TeamService {

    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final BacklogRepository backlogRepository;
    private final JdbcTemplate jdbcTemplate;

    public TeamService(TeamRepository teamRepository, UserRepository userRepository,
                       BacklogRepository backlogRepository, JdbcTemplate jdbcTemplate) {
        this.teamRepository = teamRepository;
        this.userRepository = userRepository;
        this.backlogRepository = backlogRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public List<TeamDto> getAll(UUID userId) {
        return jdbcTemplate.query(
            "SELECT t.id, t.name, t.logo_url, m.team_role " +
            "FROM teams t JOIN user_team_membership m ON t.id = m.team_id " +
            "WHERE m.user_id = ? ORDER BY t.created_at",
            (rs, row) -> new TeamDto(
                UUID.fromString(rs.getString("id")),
                rs.getString("name"),
                rs.getString("logo_url"),
                TeamRole.valueOf(rs.getString("team_role"))
            ),
            userId
        );
    }

    @Transactional
    public TeamDto create(UUID userId, CreateTeamRequest req) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Team team = new Team();
        team.setName(req.name());
        team = teamRepository.save(team);

        Backlog backlog = new Backlog();
        backlog.setTeam(team);
        backlogRepository.save(backlog);

        // Owning side of ManyToMany — writes to user_team_membership
        user.getTeams().add(team);
        userRepository.save(user);

        // Set creator as TEAM_ADMIN with full upload rights
        jdbcTemplate.update(
            "UPDATE user_team_membership SET team_role = 'TEAM_ADMIN', " +
            "can_upload_company = true, can_upload_team = true WHERE user_id = ? AND team_id = ?",
            userId, team.getId()
        );

        return new TeamDto(team.getId(), team.getName(), team.getLogoUrl(), TeamRole.TEAM_ADMIN);
    }

    @Transactional(readOnly = true)
    public List<TeamDto> getAllTeams() {
        return jdbcTemplate.query(
            "SELECT id, name, logo_url FROM teams ORDER BY created_at",
            (rs, row) -> new TeamDto(
                UUID.fromString(rs.getString("id")),
                rs.getString("name"),
                rs.getString("logo_url")
            )
        );
    }

    @Transactional(readOnly = true)
    public TeamDto getById(UUID teamId) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
        return new TeamDto(team.getId(), team.getName(), team.getLogoUrl());
    }

    @Transactional
    public TeamDto update(UUID teamId, CreateTeamRequest req) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
        team.setName(req.name());
        Team saved = teamRepository.save(team);
        return new TeamDto(saved.getId(), saved.getName(), saved.getLogoUrl());
    }

    private static final String MEMBER_SELECT =
            "SELECT u.id, u.email, u.username, u.role, m.team_role, " +
            "m.can_upload_company, m.can_upload_team, m.can_upload_group " +
            "FROM users u JOIN user_team_membership m ON u.id = m.user_id ";

    private TeamMemberDto mapMember(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new TeamMemberDto(
                UUID.fromString(rs.getString("id")),
                rs.getString("email"),
                rs.getString("username"),
                UserRole.valueOf(rs.getString("role")),
                TeamRole.valueOf(rs.getString("team_role")),
                rs.getBoolean("can_upload_company"),
                rs.getBoolean("can_upload_team"),
                rs.getBoolean("can_upload_group")
        );
    }

    @Transactional(readOnly = true)
    public List<TeamMemberDto> getMembers(UUID teamId) {
        if (!teamRepository.existsById(teamId)) {
            throw new ResourceNotFoundException("Team not found");
        }
        return jdbcTemplate.query(
                MEMBER_SELECT + "WHERE m.team_id = ? AND u.role != 'ADMIN'",
                this::mapMember, teamId);
    }

    @Transactional(readOnly = true)
    public List<TeamAbsenceDto> getTeamAbsences(UUID teamId) {
        if (!teamRepository.existsById(teamId)) {
            throw new ResourceNotFoundException("Team not found");
        }
        return jdbcTemplate.query(
            "SELECT ua.id, ua.user_id, u.username, ua.start_date, ua.end_date, ua.reason " +
            "FROM user_absences ua " +
            "JOIN users u ON u.id = ua.user_id " +
            "WHERE ua.user_id IN (SELECT m.user_id FROM user_team_membership m WHERE m.team_id = ?) " +
            "ORDER BY ua.start_date",
            (rs, row) -> new TeamAbsenceDto(
                UUID.fromString(rs.getString("id")),
                UUID.fromString(rs.getString("user_id")),
                rs.getString("username"),
                rs.getDate("start_date").toLocalDate(),
                rs.getDate("end_date").toLocalDate(),
                rs.getString("reason")
            ),
            teamId
        );
    }

    @Transactional
    public TeamMemberDto updateMemberRole(UUID teamId, UUID userId, UpdateTeamRoleRequest req) {
        if (!teamRepository.existsById(teamId)) {
            throw new ResourceNotFoundException("Team not found");
        }
        int updated = jdbcTemplate.update(
                "UPDATE user_team_membership SET team_role = ? WHERE team_id = ? AND user_id = ?",
                req.teamRole().name(), teamId, userId
        );
        if (updated == 0) throw new ResourceNotFoundException("Member not found in team");
        return jdbcTemplate.queryForObject(
                MEMBER_SELECT + "WHERE m.team_id = ? AND m.user_id = ?",
                this::mapMember, teamId, userId
        );
    }

    @Transactional
    public TeamMemberDto updateDocumentPermissions(UUID teamId, UUID targetUserId,
                                                   UUID callerId, UserRole callerRole,
                                                   UpdateDocumentPermissionsRequest req) {
        if (!teamRepository.existsById(teamId)) {
            throw new ResourceNotFoundException("Team not found");
        }
        // Only ADMIN can grant company upload rights
        if (Boolean.TRUE.equals(req.canUploadCompany()) && callerRole != UserRole.ADMIN) {
            throw new UnauthorizedException("Nur Administratoren dürfen Unternehmens-Upload-Rechte vergeben");
        }
        StringBuilder sql = new StringBuilder("UPDATE user_team_membership SET ");
        java.util.List<Object> params = new java.util.ArrayList<>();
        if (req.canUploadCompany() != null) { sql.append("can_upload_company = ?, "); params.add(req.canUploadCompany()); }
        if (req.canUploadTeam()    != null) { sql.append("can_upload_team = ?, ");    params.add(req.canUploadTeam());    }
        if (req.canUploadGroup()   != null) { sql.append("can_upload_group = ?, ");   params.add(req.canUploadGroup());   }
        if (params.isEmpty()) throw new IllegalArgumentException("No permissions provided");
        String query = sql.toString().replaceAll(", $", "") + " WHERE team_id = ? AND user_id = ?";
        params.add(teamId);
        params.add(targetUserId);
        int updated = jdbcTemplate.update(query, params.toArray());
        if (updated == 0) throw new ResourceNotFoundException("Member not found in team");
        return jdbcTemplate.queryForObject(
                MEMBER_SELECT + "WHERE m.team_id = ? AND m.user_id = ?",
                this::mapMember, teamId, targetUserId
        );
    }

    @Transactional
    public void addMember(UUID teamId, AddMemberRequest req) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
        User user = userRepository.findById(req.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (user.getRole() == UserRole.ADMIN) {
            throw new IllegalArgumentException("Admin cannot be added to a team");
        }
        user.getTeams().add(team);
        userRepository.save(user);
    }

    @Transactional
    public void removeMember(UUID teamId, UUID userId) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.getTeams().remove(team);
        userRepository.save(user);
    }

    @Transactional
    public TeamDto updateLogo(UUID teamId, String logoUrl) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
        team.setLogoUrl(logoUrl);
        Team saved = teamRepository.save(team);
        return new TeamDto(saved.getId(), saved.getName(), saved.getLogoUrl());
    }
}
