package com.actor.collaboration.document;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateDocumentRequest(
        @NotBlank @Size(max = 255) String title,
        String content,
        DocumentScope scope,
        @Size(max = 100) String groupName,
        @Size(max = 500) String folderPath) {}
