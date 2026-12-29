package com.actor.work.review;

import java.util.List;

/** Payload contained findings, and every one of them failed validation. */
public class ReviewFindingsRejectedException extends RuntimeException {

    private final List<String> rejectedFindings;

    public ReviewFindingsRejectedException(List<String> rejectedFindings) {
        super("Alle Befunde sind ungültig.");
        this.rejectedFindings = rejectedFindings == null ? List.of() : List.copyOf(rejectedFindings);
    }

    public List<String> rejectedFindings() {
        return rejectedFindings;
    }
}
