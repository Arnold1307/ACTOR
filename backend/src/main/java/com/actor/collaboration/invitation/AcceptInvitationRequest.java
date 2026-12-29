package com.actor.collaboration.invitation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AcceptInvitationRequest(
    @NotBlank @Size(min = 8, message = "Passwort muss mindestens 8 Zeichen haben") String password
) {}
