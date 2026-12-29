package com.actor.collaboration.message;

import com.actor.identity.user.User;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "message_reads")
public class MessageRead {

    @Embeddable
    public static class Id implements Serializable {
        private UUID messageId;
        private UUID userId;

        public Id() {}
        public Id(UUID messageId, UUID userId) { this.messageId = messageId; this.userId = userId; }

        public UUID getMessageId() { return messageId; }
        public UUID getUserId() { return userId; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Id id)) return false;
            return java.util.Objects.equals(messageId, id.messageId) && java.util.Objects.equals(userId, id.userId);
        }

        @Override
        public int hashCode() { return java.util.Objects.hash(messageId, userId); }
    }

    @EmbeddedId
    private Id id = new Id();

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("messageId")
    @JoinColumn(name = "message_id")
    private Message message;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("userId")
    @JoinColumn(name = "user_id")
    private User user;

    @CreationTimestamp
    private Instant readAt;

    public MessageRead() {}

    public MessageRead(Message message, User user) {
        this.message = message;
        this.user = user;
        this.id = new Id(message.getId(), user.getId());
    }

    public Id getId() { return id; }
    public Message getMessage() { return message; }
    public User getUser() { return user; }
    public Instant getReadAt() { return readAt; }
}
