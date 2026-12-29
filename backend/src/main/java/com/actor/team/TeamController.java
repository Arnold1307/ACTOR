package com.actor.team;

import com.actor.identity.user.UserRole;
import com.actor.shared.security.JwtService;
import com.actor.shared.service.FileStorageService;
import com.actor.team.TeamService;
import io.jsonwebtoken.Claims;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teams")
public class TeamController {

    private final TeamService teamService;
    private final FileStorageService fileStorageService;
    private final JwtService jwtService;

    public TeamController(TeamService teamService, FileStorageService fileStorageService, JwtService jwtService) {
        this.teamService = teamService;
        this.fileStorageService = fileStorageService;
        this.jwtService = jwtService;
    }

    @GetMapping
    public List<TeamDto> getAll(Authentication auth) {
        return teamService.getAll((UUID) auth.getPrincipal());
    }

    @PostMapping
    public TeamDto create(@Valid @RequestBody CreateTeamRequest req, Authentication auth) {
        return teamService.create((UUID) auth.getPrincipal(), req);
    }

    @GetMapping("/{teamId}")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public TeamDto getById(@PathVariable UUID teamId) {
        return teamService.getById(teamId);
    }

    @PutMapping("/{teamId}")
    @PreAuthorize("@teamSecurity.isTeamAdmin(#teamId, authentication)")
    public TeamDto update(@PathVariable UUID teamId, @Valid @RequestBody CreateTeamRequest req) {
        return teamService.update(teamId, req);
    }

    @GetMapping("/{teamId}/members")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public List<TeamMemberDto> getMembers(@PathVariable UUID teamId) {
        return teamService.getMembers(teamId);
    }

    @PostMapping("/{teamId}/members")
    @PreAuthorize("@teamSecurity.isTeamAdmin(#teamId, authentication)")
    public ResponseEntity<Void> addMember(@PathVariable UUID teamId, @Valid @RequestBody AddMemberRequest req) {
        teamService.addMember(teamId, req);
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/{teamId}/members/{userId}/role")
    @PreAuthorize("@teamSecurity.isTeamAdmin(#teamId, authentication)")
    public TeamMemberDto updateMemberRole(@PathVariable UUID teamId, @PathVariable UUID userId,
                                          @Valid @RequestBody UpdateTeamRoleRequest req) {
        return teamService.updateMemberRole(teamId, userId, req);
    }

    @DeleteMapping("/{teamId}/members/{userId}")
    @PreAuthorize("@teamSecurity.isTeamAdmin(#teamId, authentication)")
    public ResponseEntity<Void> removeMember(@PathVariable UUID teamId, @PathVariable UUID userId) {
        teamService.removeMember(teamId, userId);
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/{teamId}/members/{userId}/document-permissions")
    @PreAuthorize("@teamSecurity.canManageDocumentPermissions(#teamId, authentication)")
    public TeamMemberDto updateDocumentPermissions(@PathVariable UUID teamId, @PathVariable UUID userId,
                                                   @RequestBody UpdateDocumentPermissionsRequest req,
                                                   Authentication auth) {
        UUID callerId = (UUID) auth.getPrincipal();
        UserRole callerRole = jwtService.getRole((Claims) auth.getDetails());
        return teamService.updateDocumentPermissions(teamId, userId, callerId, callerRole, req);
    }

    @GetMapping("/{teamId}/absences")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public List<TeamAbsenceDto> getTeamAbsences(@PathVariable UUID teamId) {
        return teamService.getTeamAbsences(teamId);
    }

    @PostMapping("/{teamId}/logo")
    @PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")
    public TeamDto uploadLogo(@PathVariable UUID teamId,
                              @RequestParam("file") MultipartFile file) throws Exception {
        String logoUrl = fileStorageService.store(file, "team-" + teamId);
        return teamService.updateLogo(teamId, logoUrl);
    }
}
