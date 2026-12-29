package com.actor.collaboration.directmessage;

import java.time.Instant;
import java.util.UUID;

public record DirectMessageDto(
        UUID id,
        UUID teamId,
        UUID senderId,
        String senderUsername,
        UUID receiverId,
        String receiverUsername,
        String content,
        Instant createdAt) {}
