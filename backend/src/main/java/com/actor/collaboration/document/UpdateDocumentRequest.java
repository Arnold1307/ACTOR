package com.actor.collaboration.document;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateDocumentRequest(
        @NotBlank @Size(max = 255) String title,
        String content,
        @Size(max = 500) String folderPath) {}
