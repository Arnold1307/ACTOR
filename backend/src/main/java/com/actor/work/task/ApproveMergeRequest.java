package com.actor.work.task;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.util.List;

public record ApproveMergeRequest(
        @NotBlank
        @Pattern(regexp = "^[0-9a-f]{7,64}$", message = "mergeCommit muss 7 bis 64 Kleinbuchstaben-Hex-Zeichen sein.")
        String mergeCommit,
        List<String> commits
) {}
