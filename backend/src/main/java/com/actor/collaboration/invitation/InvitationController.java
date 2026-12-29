package com.actor.collaboration.invitation;

import com.actor.identity.auth.AuthResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
public class InvitationController {

    private final InvitationService invitationService;

    public InvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @PostMapping("/api/v1/teams/{teamId}/invitations")
    @PreAuthorize("@teamSecurity.canInvite(#teamId, authentication)")
    public ResponseEntity<InvitationDto> invite(@PathVariable UUID teamId,
                                                @Valid @RequestBody CreateInvitationRequest req,
                                                Authentication auth) {
        UUID inviterId = (UUID) auth.getPrincipal();
        InvitationDto dto = invitationService.create(teamId, inviterId, req);
        return ResponseEntity.ok(dto);
    }

    @GetMapping("/api/v1/invitations/{token}")
    public ResponseEntity<InvitationDto> getByToken(@PathVariable UUID token) {
        return ResponseEntity.ok(invitationService.getByToken(token));
    }

    @PostMapping("/api/v1/invitations/{token}/accept")
    public ResponseEntity<AuthResponse> accept(@PathVariable UUID token,
                                               @Valid @RequestBody AcceptInvitationRequest req) {
        return ResponseEntity.ok(invitationService.accept(token, req));
    }
}
