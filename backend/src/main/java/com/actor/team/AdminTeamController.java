package com.actor.team;

import com.actor.collaboration.invitation.CreateInvitationRequest;
import com.actor.collaboration.invitation.InvitationService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/teams")
@PreAuthorize("hasRole('ADMIN')")
public class AdminTeamController {

    private final TeamService teamService;
    private final InvitationService invitationService;

    public AdminTeamController(TeamService teamService, InvitationService invitationService) {
        this.teamService = teamService;
        this.invitationService = invitationService;
    }

    @GetMapping
    public List<TeamDto> getAllTeams() {
        return teamService.getAllTeams();
    }

    @PostMapping
    public TeamDto createWithPo(@Valid @RequestBody CreateTeamWithPoRequest req, Authentication auth) {
        UUID adminId = (UUID) auth.getPrincipal();
        TeamDto team = teamService.create(adminId, new CreateTeamRequest(req.teamName()));
        invitationService.create(team.id(), adminId,
                new CreateInvitationRequest(req.poEmail(), req.poName(), TeamRole.PRODUCT_OWNER));
        return team;
    }
}
