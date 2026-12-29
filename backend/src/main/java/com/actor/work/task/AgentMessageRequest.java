package com.actor.work.task;

import java.util.List;
import java.util.UUID;

public record AgentMessageRequest(String userMessage, List<UUID> documentIds) {}
