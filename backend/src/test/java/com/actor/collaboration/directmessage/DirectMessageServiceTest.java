package com.actor.collaboration.directmessage;

import com.actor.identity.user.User;
import com.actor.identity.user.UserRepository;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DirectMessageServiceTest {

    @Mock DirectMessageRepository dmRepository;
    @Mock TeamRepository teamRepository;
    @Mock UserRepository userRepository;
    @Mock JdbcTemplate jdbcTemplate;

    private DirectMessageService service;
    private final UUID teamId = UUID.randomUUID();
    private final UUID senderId = UUID.randomUUID();
    private final UUID receiverId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new DirectMessageService(dmRepository, teamRepository, userRepository, jdbcTemplate);
    }

    @Test
    void sendRejectsReceiverOutsideTheTeam() {
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(new Team()));
        when(userRepository.findById(senderId)).thenReturn(Optional.of(user(senderId, "sender")));
        when(jdbcTemplate.queryForObject(anyString(), eq(Boolean.class), eq(teamId), eq(receiverId)))
                .thenReturn(false);

        assertThatThrownBy(() -> service.send(teamId, senderId, receiverId, new SendDirectMessageRequest("hello")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Receiver not found");
        verify(userRepository, never()).findById(receiverId);
        verifyNoInteractions(dmRepository);
    }

    @Test
    void sendPersistsMessageWhenReceiverBelongsToTheTeam() {
        Team team = new Team();
        team.setId(teamId);
        User sender = user(senderId, "sender");
        User receiver = user(receiverId, "receiver");
        when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));
        when(userRepository.findById(senderId)).thenReturn(Optional.of(sender));
        when(jdbcTemplate.queryForObject(anyString(), eq(Boolean.class), eq(teamId), eq(receiverId)))
                .thenReturn(true);
        when(userRepository.findById(receiverId)).thenReturn(Optional.of(receiver));
        when(dmRepository.save(any(DirectMessage.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DirectMessageDto result = service.send(teamId, senderId, receiverId, new SendDirectMessageRequest("hello"));

        assertThat(result.teamId()).isEqualTo(teamId);
        assertThat(result.senderId()).isEqualTo(senderId);
        assertThat(result.receiverId()).isEqualTo(receiverId);
        assertThat(result.content()).isEqualTo("hello");
        verify(dmRepository).save(any(DirectMessage.class));
    }

    private static User user(UUID id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        return user;
    }
}
