package com.actor.work.agent;

import com.actor.identity.user.User;
import com.actor.team.Team;
import com.actor.work.sprint.Sprint;
import com.actor.work.task.Task;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AgentProactiveChatServiceTest {

    @Mock AgentNotificationRepository notificationRepository;
    @Mock AgentChatMessageRepository chatRepository;

    AgentProactiveChatService service;

    Task task;
    User assignee;
    Team team;

    @BeforeEach
    void setUp() {
        service = new AgentProactiveChatService(notificationRepository, chatRepository);

        assignee = new User();
        assignee.setUsername("dev@example.com");

        team = new Team();
        team.setName("Team Alpha");

        Sprint sprint = new Sprint();
        sprint.setTeam(team);

        task = new Task();
        task.setAssignee(assignee);
        task.setSprint(sprint);
    }

    @Test
    void notify_savesNotificationAndChatMessage() {
        service.notify(task, AgentRole.CODER, "Code wurde generiert.");

        verify(notificationRepository).save(any(AgentNotification.class));

        ArgumentCaptor<AgentChatMessage> captor = ArgumentCaptor.forClass(AgentChatMessage.class);
        verify(chatRepository).save(captor.capture());

        AgentChatMessage msg = captor.getValue();
        assertThat(msg.isFromAgent()).isTrue();
        assertThat(msg.getContent()).isEqualTo("Code wurde generiert.");
        assertThat(msg.getUser()).isEqualTo(assignee);
        assertThat(msg.getTeam()).isEqualTo(team);
        assertThat(msg.getReferencedTaskId()).isEqualTo(task.getId());
    }

    @Test
    void notify_skipsWhenNoAssignee() {
        task.setAssignee(null);

        service.notify(task, AgentRole.CODER, "irrelevant");

        verifyNoInteractions(notificationRepository, chatRepository);
    }

    @Test
    void notify_skipsWhenTeamCannotBeResolved() {
        task.setSprint(null);
        task.setBacklog(null);

        service.notify(task, AgentRole.CODER, "irrelevant");

        verifyNoInteractions(notificationRepository, chatRepository);
    }
}
