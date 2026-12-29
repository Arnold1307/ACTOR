package com.actor.collaboration.directmessage;

import com.actor.identity.user.User;
import com.actor.identity.user.UserRepository;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class DirectMessageService {

    private final DirectMessageRepository dmRepository;
    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final JdbcTemplate jdbcTemplate;

    public DirectMessageService(DirectMessageRepository dmRepository,
                                TeamRepository teamRepository,
                                UserRepository userRepository,
                                JdbcTemplate jdbcTemplate) {
        this.dmRepository = dmRepository;
        this.teamRepository = teamRepository;
        this.userRepository = userRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public List<DirectMessageDto> getConversation(UUID teamId, UUID currentUserId, UUID partnerId) {
        return dmRepository.findConversation(teamId, currentUserId, partnerId)
                .stream().map(this::toDto).toList();
    }

    @Transactional
    public DirectMessageDto send(UUID teamId, UUID senderId, UUID receiverId, SendDirectMessageRequest req) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
        User sender = userRepository.findById(senderId)
                .orElseThrow(() -> new ResourceNotFoundException("Sender not found"));
        Boolean receiverIsTeamMember = jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM user_team_membership WHERE team_id = ? AND user_id = ?)",
                Boolean.class, teamId, receiverId);
        if (!Boolean.TRUE.equals(receiverIsTeamMember)) {
            // Return the same result for unknown users and users outside this team.
            throw new ResourceNotFoundException("Receiver not found");
        }
        User receiver = userRepository.findById(receiverId)
                .orElseThrow(() -> new ResourceNotFoundException("Receiver not found"));
        DirectMessage dm = new DirectMessage();
        dm.setTeam(team);
        dm.setSender(sender);
        dm.setReceiver(receiver);
        dm.setContent(req.content());
        return toDto(dmRepository.save(dm));
    }

    @Transactional(readOnly = true)
    public List<DirectConversationDto> getConversations(UUID teamId, UUID userId) {
        List<UUID> partnerIds = dmRepository.findConversationPartnerIds(teamId, userId);
        if (partnerIds.isEmpty()) return List.of();

        Map<UUID, User> partnerMap = userRepository.findAllById(partnerIds)
                .stream().collect(Collectors.toMap(User::getId, u -> u));

        return partnerIds.stream().map(partnerId -> {
            User partner = partnerMap.get(partnerId);
            if (partner == null) return null;
            List<DirectMessage> msgs = dmRepository.findConversation(teamId, userId, partnerId);
            DirectMessageDto last = msgs.isEmpty() ? null : toDto(msgs.get(msgs.size() - 1));
            return new DirectConversationDto(partner.getId(), partner.getUsername(), last);
        }).filter(Objects::nonNull).toList();
    }

    private DirectMessageDto toDto(DirectMessage dm) {
        return new DirectMessageDto(
                dm.getId(),
                dm.getTeam().getId(),
                dm.getSender().getId(),
                dm.getSender().getUsername(),
                dm.getReceiver().getId(),
                dm.getReceiver().getUsername(),
                dm.getContent(),
                dm.getCreatedAt()
        );
    }
}
