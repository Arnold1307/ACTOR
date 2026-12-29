package com.actor.shared.exception;

public class VcsIntegrationException extends RuntimeException {
    public VcsIntegrationException(String message) {
        super(message);
    }
    public VcsIntegrationException(String message, Throwable cause) {
        super(message, cause);
    }
}
