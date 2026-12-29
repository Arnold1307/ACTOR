package com.actor.collaboration.directmessage;

import jakarta.validation.constraints.NotBlank;

public record SendDirectMessageRequest(@NotBlank String content) {}
