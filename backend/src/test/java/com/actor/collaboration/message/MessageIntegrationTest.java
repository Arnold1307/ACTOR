package com.actor.collaboration.message;

import com.actor.AbstractIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SuppressWarnings("unchecked")
@Tag("docker")
class MessageIntegrationTest extends AbstractIntegrationTest {

    @Test
    void sendMessage_andGetMessages_returnsContent() {
        // Arrange
        Map<String, Object> auth = register("msgsender@example.com", "msgsender", "password123");
        String token = (String) auth.get("token");

        List<Map<String, Object>> teams =
                (List<Map<String, Object>>) get("/users/me/teams", token, List.class);
        String teamId = (String) teams.get(0).get("id");

        // Act — send a message
        Map<String, Object> req = Map.of("content", "Hello, this is a test message!");
        ResponseEntity<Map> sendResponse = restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/messages",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(req, authHeaders(token)),
                Map.class
        );

        assertThat(sendResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> sent = sendResponse.getBody();
        assertThat(sent).isNotNull();
        assertThat(sent.get("content")).isEqualTo("Hello, this is a test message!");
        assertThat(sent.get("senderUsername")).isEqualTo("msgsender");

        // Act — retrieve messages
        List<Map<String, Object>> messages =
                (List<Map<String, Object>>) get("/teams/" + teamId + "/messages", token, List.class);

        // Assert
        assertThat(messages).isNotEmpty();
        assertThat(messages.stream()
                .anyMatch(m -> "Hello, this is a test message!".equals(m.get("content"))))
                .isTrue();
    }

    @Test
    void markAllRead_resetsUnreadCount() {
        // Arrange
        Map<String, Object> auth = register("unreaduser@example.com", "unreaduser", "password123");
        String token = (String) auth.get("token");

        List<Map<String, Object>> teams =
                (List<Map<String, Object>>) get("/users/me/teams", token, List.class);
        String teamId = (String) teams.get(0).get("id");

        // Send a message (the sender's own messages also count as unread until marked)
        Map<String, Object> req = Map.of("content", "Unread message");
        restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/messages",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(req, authHeaders(token)),
                Map.class
        );

        // Check that unread count is > 0
        Map<String, Object> unreadBefore =
                get("/teams/" + teamId + "/messages/unread-count", token, Map.class);
        int countBefore = ((Number) unreadBefore.get("count")).intValue();
        assertThat(countBefore).isGreaterThan(0);

        // Act — mark all messages as read
        ResponseEntity<Void> markResponse = restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/messages/mark-read",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(authHeaders(token)),
                Void.class
        );
        assertThat(markResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        // Assert — unread count should be 0
        Map<String, Object> unreadAfter =
                get("/teams/" + teamId + "/messages/unread-count", token, Map.class);
        int countAfter = ((Number) unreadAfter.get("count")).intValue();
        assertThat(countAfter).isZero();
    }
}
