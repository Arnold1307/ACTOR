package com.actor.team;

import java.util.UUID;

public record TeamDto(UUID id, String name, String logoUrl, TeamRole userTeamRole) {
    public TeamDto(UUID id, String name, String logoUrl) {
        this(id, name, logoUrl, null);
    }
}
