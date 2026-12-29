package com.actor.collaboration.document;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record DocumentDto(
        UUID id,
        UUID teamId,
        UUID createdById,
        String createdByUsername,
        String title,
        String content,
        String fileUrl,
        DocumentSourceType sourceType,
        DocumentScope scope,
        String groupName,
        String folderPath,
        Instant createdAt,
        Instant updatedAt,
        int outgoingLinkCount,
        List<DocumentLinkDto> linksTo,
        List<DocumentLinkDto> linkedFrom,
        boolean retro,
        boolean retroClosed) {}
