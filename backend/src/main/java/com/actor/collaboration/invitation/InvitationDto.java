package com.actor.collaboration.invitation;

import com.actor.team.TeamRole;

import java.time.Instant;
import java.util.UUID;

public record InvitationDto(
    UUID id,
    String teamName,
    String inviterName,
    String email,
    TeamRole teamRole,
    boolean expired,
    Instant expiresAt,
    boolean accountExists
) {}
