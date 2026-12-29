package com.actor.integration.vcs;

import com.actor.integration.vcs.VcsProvider;

import java.util.UUID;

public record VcsConnectionDto(UUID id, UUID teamId, VcsProvider provider, String name, String repoUrl,
                                String defaultBranch, boolean active) {}
