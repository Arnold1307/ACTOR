package com.actor.team;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateTeamWithPoRequest(
        @NotBlank @Size(min = 2, max = 100) String teamName,
        @NotBlank @Email String poEmail,
        @NotBlank @Size(max = 100) String poName
) {}
