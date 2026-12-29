package com.actor.shared.exception;

/** Falsche E-Mail oder falsches Passwort bei der Anmeldung. Die Antwort ist 401 und nennt nicht, was falsch war. */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Invalid credentials");
    }
}
