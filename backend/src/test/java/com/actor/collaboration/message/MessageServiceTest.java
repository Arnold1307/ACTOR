package com.actor.collaboration.message;

import com.actor.identity.user.User;
import com.actor.identity.user.UserRepository;
import com.actor.identity.user.UserRole;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MessageServiceTest {

    @Mock MessageRepository messageRepository;
    @Mock MessageReadRepository messageReadRepository;
    @Mock TeamRepository teamRepository;
    @Mock UserRepository userRepository;

    MessageService messageService;

    UUID teamId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    UUID messageId = UUID.randomUUID();

    Team team;
    User sender;

    @BeforeEach
    void setUp() {
        messageService = new MessageService(
                messageRepository, messageReadRepository, teamRepository, userRepository);

        team = new Team();
        team.setId(teamId);
        team.setName("Test Team");

        sender = new User();
        sender.setId(userId);
        sender.setEmail("sender@actor.dev");
        sender.setUsername("senderuser");
        sender.setRole(UserRole.USER);
    }

    // ── send ──────────────────────────────────────────────────────────────────

    @Test
    void send_savesMessageAndReturnsDtoWithCorrectContent() {
        // Arrange
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));
        when(userRepository.findById(userId)).thenReturn(Optional.of(sender));

        Message savedMessage = buildMessage(messageId, team, sender, "Hello team!");
        when(messageRepository.save(any(Message.class))).thenReturn(savedMessage);

        CreateMessageRequest req = new CreateMessageRequest("Hello team!");

        // Act
        MessageDto result = messageService.send(teamId, userId, req);

        // Assert
        assertThat(result.content()).isEqualTo("Hello team!");
        assertThat(result.teamId()).isEqualTo(teamId);
        assertThat(result.senderId()).isEqualTo(userId);
        assertThat(result.senderUsername()).isEqualTo("senderuser");
        verify(messageRepository).save(any(Message.class));
    }

    @Test
    void send_throwsResourceNotFoundWhenTeamDoesNotExist() {
        // Arrange
        when(teamRepository.findById(teamId)).thenReturn(Optional.empty());

        CreateMessageRequest req = new CreateMessageRequest("Hello?");

        // Act & Assert
        assertThatThrownBy(() -> messageService.send(teamId, userId, req))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Team not found");
    }

    @Test
    void send_throwsResourceNotFoundWhenSenderDoesNotExist() {
        // Arrange
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        CreateMessageRequest req = new CreateMessageRequest("Hello?");

        // Act & Assert
        assertThatThrownBy(() -> messageService.send(teamId, userId, req))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User not found");
    }

    // ── getUnreadCount ────────────────────────────────────────────────────────

    @Test
    void getUnreadCount_delegatesToRepository() {
        // Arrange
        when(messageRepository.countUnread(teamId, userId)).thenReturn(5L);

        // Act
        long count = messageService.getUnreadCount(teamId, userId);

        // Assert
        assertThat(count).isEqualTo(5L);
        verify(messageRepository).countUnread(teamId, userId);
    }

    @Test
    void getUnreadCount_returnsZeroWhenNoUnread() {
        // Arrange
        when(messageRepository.countUnread(teamId, userId)).thenReturn(0L);

        // Act
        long count = messageService.getUnreadCount(teamId, userId);

        // Assert
        assertThat(count).isZero();
    }

    // ── markAllRead ───────────────────────────────────────────────────────────

    @Test
    void markAllRead_savesMessageReadEntriesForUnreadMessages() {
        // Arrange
        Message msg1 = buildMessage(UUID.randomUUID(), team, sender, "First message");
        Message msg2 = buildMessage(UUID.randomUUID(), team, sender, "Second message");
        when(messageRepository.findByTeamIdOrderByCreatedAtAsc(teamId)).thenReturn(List.of(msg1, msg2));
        when(messageReadRepository.findReadMessageIdsByUserAndTeam(userId, teamId)).thenReturn(Set.of());
        when(userRepository.findById(userId)).thenReturn(Optional.of(sender));

        // Act
        messageService.markAllRead(teamId, userId);

        // Assert
        verify(messageReadRepository).saveAll(argThat(reads -> {
            var list = (List<?>) reads;
            return list.size() == 2;
        }));
    }

    @Test
    void markAllRead_doesNotSaveWhenAllAlreadyRead() {
        // Arrange
        UUID msg1Id = UUID.randomUUID();
        Message msg1 = buildMessage(msg1Id, team, sender, "Already read");
        when(messageRepository.findByTeamIdOrderByCreatedAtAsc(teamId)).thenReturn(List.of(msg1));
        when(messageReadRepository.findReadMessageIdsByUserAndTeam(userId, teamId))
                .thenReturn(Set.of(msg1Id));

        // Act
        messageService.markAllRead(teamId, userId);

        // Assert — saveAll should NOT be called since all messages are already read
        verify(messageReadRepository, never()).saveAll(any());
    }

    @Test
    void markAllRead_onlyMarksUnreadMessages() {
        // Arrange
        UUID alreadyReadId = UUID.randomUUID();
        UUID unreadId = UUID.randomUUID();
        Message alreadyRead = buildMessage(alreadyReadId, team, sender, "Old message");
        Message unread = buildMessage(unreadId, team, sender, "New message");

        when(messageRepository.findByTeamIdOrderByCreatedAtAsc(teamId))
                .thenReturn(List.of(alreadyRead, unread));
        when(messageReadRepository.findReadMessageIdsByUserAndTeam(userId, teamId))
                .thenReturn(Set.of(alreadyReadId));
        when(userRepository.findById(userId)).thenReturn(Optional.of(sender));

        // Act
        messageService.markAllRead(teamId, userId);

        // Assert — only the unread message should be saved
        verify(messageReadRepository).saveAll(argThat(reads -> {
            var list = (List<?>) reads;
            return list.size() == 1;
        }));
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private Message buildMessage(UUID id, Team team, User sender, String content) {
        Message message = new Message();
        message.setId(id);
        message.setTeam(team);
        message.setSender(sender);
        message.setContent(content);
        return message;
    }
}
