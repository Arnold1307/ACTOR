package com.actor.work.review;

/** Transient data-access failure before an agent-handoff receipt exists. */
public class ReviewHandoffRetryableException extends RuntimeException {

    public ReviewHandoffRetryableException(String message, Throwable cause) {
        super(message, cause);
    }
}
