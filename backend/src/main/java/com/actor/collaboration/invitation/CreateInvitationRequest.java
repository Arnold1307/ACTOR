package com.actor.collaboration.invitation;

import com.actor.team.TeamRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateInvitationRequest(
    @NotBlank @Email String email,
    @NotBlank @Size(max = 100) String name,
    @NotNull TeamRole teamRole
) {}
