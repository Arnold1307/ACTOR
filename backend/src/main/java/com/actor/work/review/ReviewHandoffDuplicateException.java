package com.actor.work.review;

/** A concurrent insert lost the idempotency race. The transaction must roll back its own writes. */
public class ReviewHandoffDuplicateException extends RuntimeException {

    private final ReviewFeedbackResultDto result;

    public ReviewHandoffDuplicateException(ReviewFeedbackResultDto result) {
        super("Agent-Handoff wurde parallel bereits quittiert.");
        this.result = result;
    }

    public ReviewFeedbackResultDto result() {
        return result;
    }
}
