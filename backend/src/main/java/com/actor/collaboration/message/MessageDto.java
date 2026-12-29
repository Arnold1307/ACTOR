package com.actor.collaboration.message;

import java.time.Instant;
import java.util.UUID;

public record MessageDto(
        UUID id,
        UUID teamId,
        UUID senderId,
        String senderUsername,
        String content,
        Instant createdAt) {}
