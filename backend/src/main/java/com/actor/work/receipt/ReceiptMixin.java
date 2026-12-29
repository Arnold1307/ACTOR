package com.actor.work.receipt;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import de.sdlc.contracts.events.ReceiptStatus;

import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public interface ReceiptMixin {

    @JsonProperty("event_id")
    UUID eventId();

    @JsonProperty("receiver")
    String receiver();

    @JsonProperty("status")
    ReceiptStatus status();

    @JsonProperty("reason")
    String reason();

    @JsonProperty("received_at")
    Instant receivedAt();
}
