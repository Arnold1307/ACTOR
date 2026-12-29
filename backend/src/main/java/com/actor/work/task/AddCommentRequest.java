package com.actor.work.task;

import jakarta.validation.constraints.NotBlank;

public record AddCommentRequest(@NotBlank String content) {}
