package com.actor.work.receipt;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "received_event")
public class ReceivedEvent {

    @Id
    @Column(name = "event_id")
    private UUID eventId;

    @Column(name = "endpoint", nullable = false)
    private String endpoint;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "reason")
    private String reason;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    protected ReceivedEvent() {
    }

    public ReceivedEvent(UUID eventId, String endpoint, String status, String reason, Instant receivedAt) {
        this.eventId = eventId;
        this.endpoint = endpoint;
        this.status = status;
        this.reason = reason;
        this.receivedAt = receivedAt;
    }

    public UUID getEventId() {
        return eventId;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public String getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }
}
