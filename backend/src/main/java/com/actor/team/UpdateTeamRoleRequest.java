package com.actor.team;

import jakarta.validation.constraints.NotNull;

public record UpdateTeamRoleRequest(@NotNull TeamRole teamRole) {}
