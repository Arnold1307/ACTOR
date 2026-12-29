package com.actor.shared.security;

import io.jsonwebtoken.Claims;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component("teamSecurity")
public class TeamSecurity {

    private final JwtService jwtService;
    private final JdbcTemplate jdbcTemplate;

    public TeamSecurity(JwtService jwtService, JdbcTemplate jdbcTemplate) {
        this.jwtService = jwtService;
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean isMember(UUID teamId, Authentication authentication) {
        if (authentication == null || authentication.getDetails() == null) return false;
        Claims claims = (Claims) authentication.getDetails();
        if ("ADMIN".equals(jwtService.getRole(claims).name())) return true;
        return jwtService.getTeamIds(claims).contains(teamId);
    }

    /**
     * Task-Zugriff nur für Mitglieder des Teams, zu dem die Task gehört (über Sprint oder Backlog).
     * Unbekannte Task oder Task ohne Team: verweigert. Der Admin-Sonderfall gilt wie bei {@link #isMember}.
     */
    public boolean canAccessTask(UUID taskId, Authentication authentication) {
        if (authentication == null || authentication.getDetails() == null || taskId == null) return false;
        java.util.List<UUID> teams = jdbcTemplate.query(
                "SELECT COALESCE(s.team_id, b.team_id) FROM tasks t "
                        + "LEFT JOIN sprints s ON s.id = t.sprint_id "
                        + "LEFT JOIN backlogs b ON b.id = t.backlog_id "
                        + "WHERE t.id = ?",
                (rs, rowNum) -> rs.getObject(1, UUID.class), taskId);
        if (teams.isEmpty() || teams.get(0) == null) return false;
        return isMember(teams.get(0), authentication);
    }

    /**
     * Sprint-Zugriff nur für Mitglieder des Teams, zu dem der Sprint gehört.
     * Unbekannter Sprint: verweigert. Der Admin-Sonderfall gilt wie bei {@link #isMember}.
     */
    public boolean canAccessSprint(UUID sprintId, Authentication authentication) {
        if (authentication == null || authentication.getDetails() == null || sprintId == null) return false;
        java.util.List<UUID> teams = jdbcTemplate.query(
                "SELECT team_id FROM sprints WHERE id = ?",
                (rs, rowNum) -> rs.getObject(1, UUID.class), sprintId);
        if (teams.isEmpty() || teams.get(0) == null) return false;
        return isMember(teams.get(0), authentication);
    }

    public boolean isTeamAdmin(UUID teamId, Authentication authentication) {
        if (!isMember(teamId, authentication)) return false;
        Claims claims = (Claims) authentication.getDetails();
        String role = jwtService.getRole(claims).name();
        if ("TEAM_ADMIN".equals(role) || "ADMIN".equals(role)) return true;
        // TEAM_ADMIN- und PO-Memberships haben volle Team-Admin-Rechte. Der JWT-Role-Claim
        // allein reicht nicht: er spiegelt user.role (USER/TEAM_ADMIN/ADMIN), nicht die
        // teambezogene Rolle — TeamService.create()/AuthService.register() schreiben
        // team_role='TEAM_ADMIN' fuer den Gruender (TD-4).
        UUID userId = (UUID) authentication.getPrincipal();
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_team_membership WHERE team_id = ? AND user_id = ? "
                        + "AND team_role IN ('TEAM_ADMIN', 'PRODUCT_OWNER')",
                Integer.class, teamId, userId
        );
        return count != null && count > 0;
    }

    public boolean isScrumMasterOrAdmin(UUID teamId, Authentication authentication) {
        if (isTeamAdmin(teamId, authentication)) return true;
        if (!isMember(teamId, authentication)) return false;
        UUID userId = (UUID) authentication.getPrincipal();
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_team_membership WHERE team_id = ? AND user_id = ? AND team_role = 'SCRUM_MASTER'",
                Integer.class, teamId, userId
        );
        return count != null && count > 0;
    }

    public boolean canInvite(UUID teamId, Authentication authentication) {
        if (isTeamAdmin(teamId, authentication)) return true;
        if (!isMember(teamId, authentication)) return false;
        UUID userId = (UUID) authentication.getPrincipal();
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_team_membership WHERE team_id = ? AND user_id = ? " +
                "AND team_role IN ('PRODUCT_OWNER', 'SCRUM_MASTER')",
                Integer.class, teamId, userId
        );
        return count != null && count > 0;
    }

    public boolean canManageDocumentPermissions(UUID teamId, Authentication authentication) {
        if (isTeamAdmin(teamId, authentication)) return true;
        if (!isMember(teamId, authentication)) return false;
        UUID userId = (UUID) authentication.getPrincipal();
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_team_membership WHERE team_id = ? AND user_id = ? " +
                "AND team_role IN ('SCRUM_MASTER', 'PRODUCT_OWNER')",
                Integer.class, teamId, userId
        );
        return count != null && count > 0;
    }
}
