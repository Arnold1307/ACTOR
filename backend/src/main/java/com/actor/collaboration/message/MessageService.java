package com.actor.collaboration.message;

import com.actor.collaboration.message.Message;
import com.actor.collaboration.message.MessageRead;
import com.actor.team.Team;
import com.actor.identity.user.User;
import com.actor.collaboration.message.CreateMessageRequest;
import com.actor.collaboration.message.MessageDto;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.collaboration.message.MessageReadRepository;
import com.actor.collaboration.message.MessageRepository;
import com.actor.team.TeamRepository;
import com.actor.identity.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class MessageService {

    private final MessageRepository messageRepository;
    private final MessageReadRepository messageReadRepository;
    private final TeamRepository teamRepository;
    private final UserRepository userRepository;

    public MessageService(MessageRepository messageRepository,
                          MessageReadRepository messageReadRepository,
                          TeamRepository teamRepository,
                          UserRepository userRepository) {
        this.messageRepository = messageRepository;
        this.messageReadRepository = messageReadRepository;
        this.teamRepository = teamRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<MessageDto> getAll(UUID teamId) {
        return messageRepository.findByTeamIdOrderByCreatedAtAsc(teamId)
                .stream().map(this::toDto).toList();
    }

    @Transactional
    public MessageDto send(UUID teamId, UUID senderId, CreateMessageRequest req) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
        User sender = userRepository.findById(senderId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Message msg = new Message();
        msg.setTeam(team);
        msg.setSender(sender);
        msg.setContent(req.content());
        return toDto(messageRepository.save(msg));
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(UUID teamId, UUID userId) {
        return messageRepository.countUnread(teamId, userId);
    }

    @Transactional
    public void markAllRead(UUID teamId, UUID userId) {
        java.util.Set<UUID> alreadyRead = messageReadRepository.findReadMessageIdsByUserAndTeam(userId, teamId);

        List<Message> unread = messageRepository.findByTeamIdOrderByCreatedAtAsc(teamId)
                .stream()
                .filter(m -> !alreadyRead.contains(m.getId()))
                .toList();

        if (unread.isEmpty()) return;

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<MessageRead> reads = unread.stream()
                .map(m -> new MessageRead(m, user))
                .toList();
        messageReadRepository.saveAll(reads);
    }

    private MessageDto toDto(Message m) {
        return new MessageDto(
                m.getId(),
                m.getTeam().getId(),
                m.getSender() != null ? m.getSender().getId() : null,
                m.getSender() != null ? m.getSender().getUsername() : null,
                m.getContent(),
                m.getCreatedAt()
        );
    }
}
