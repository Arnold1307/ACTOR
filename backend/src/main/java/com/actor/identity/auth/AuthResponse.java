package com.actor.identity.auth;

import com.actor.identity.user.UserDto;

public record AuthResponse(String token, UserDto user) {}
