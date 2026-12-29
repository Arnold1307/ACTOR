package com.actor.integration.vcs;

public record UpdateVcsConnectionRequest(String name, String accessToken, String defaultBranch) {}
