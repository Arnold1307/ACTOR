package com.actor.work.task;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record SelectAgentRequest(@NotNull UUID agentId) {}
