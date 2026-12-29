package com.actor.collaboration.directmessage;

import java.util.UUID;

public record DirectConversationDto(
        UUID partnerId,
        String partnerUsername,
        DirectMessageDto lastMessage) {}
