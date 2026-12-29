package com.actor.team;

import com.actor.identity.user.UserRole;

import java.util.UUID;

public record TeamMemberDto(
        UUID id,
        String email,
        String username,
        UserRole role,
        TeamRole teamRole,
        boolean canUploadCompany,
        boolean canUploadTeam,
        boolean canUploadGroup
) {}
