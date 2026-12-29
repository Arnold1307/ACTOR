package com.actor.shared.exception;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
    String error,
    String message,
    int status,
    String timestamp
) {
    public static ErrorResponse of(int status, String error, String message) {
        return new ErrorResponse(error, message, status, java.time.Instant.now().toString());
    }
}
