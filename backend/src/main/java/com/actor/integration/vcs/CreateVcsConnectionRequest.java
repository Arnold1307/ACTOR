package com.actor.integration.vcs;

import com.actor.integration.vcs.VcsProvider;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateVcsConnectionRequest(
        @NotNull VcsProvider provider,
        @NotBlank String name,
        @NotBlank String repoUrl,
        @NotBlank String accessToken,
        String defaultBranch) {}
