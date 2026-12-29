package com.actor.work.agent;

import com.actor.identity.user.User;
import com.actor.team.Team;
import com.actor.work.task.Task;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AgentProactiveChatService {

    private static final Logger log = LoggerFactory.getLogger(AgentProactiveChatService.class);

    private final AgentNotificationRepository notificationRepository;
    private final AgentChatMessageRepository chatRepository;

    public AgentProactiveChatService(AgentNotificationRepository notificationRepository,
                                     AgentChatMessageRepository chatRepository) {
        this.notificationRepository = notificationRepository;
        this.chatRepository = chatRepository;
    }

    @Async
    @Transactional
    public void notify(Task task, AgentRole agentRole, String message) {
        User assignee = task.getAssignee();
        if (assignee == null) {
            log.debug("No assignee for task {}, skipping agent notification", task.getId());
            return;
        }

        Team team = task.getSprint() != null ? task.getSprint().getTeam()
                : task.getBacklog() != null ? task.getBacklog().getTeam() : null;
        if (team == null) {
            log.debug("Cannot resolve team for task {}, skipping notification", task.getId());
            return;
        }

        AgentNotification notification = new AgentNotification();
        notification.setTask(task);
        notification.setTeam(team);
        notification.setTargetUser(assignee);
        notification.setAgentRole(agentRole);
        notification.setMessage(message);
        notificationRepository.save(notification);

        AgentChatMessage chatMessage = new AgentChatMessage();
        chatMessage.setTeam(team);
        chatMessage.setUser(assignee);
        chatMessage.setContent(message);
        chatMessage.setFromAgent(true);
        chatMessage.setReferencedTaskId(task.getId());
        chatRepository.save(chatMessage);

        log.info("Agent notification + chat entry saved for user {} task {}", assignee.getUsername(), task.getId());
    }
}
