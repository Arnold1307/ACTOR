package com.actor.identity.user;

import jakarta.validation.constraints.Size;

public record UpdateUserRequest(@Size(min = 2, max = 50) String username) {}
