package com.actor.collaboration.message;

import com.actor.collaboration.message.MessageRead;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Set;
import java.util.UUID;

public interface MessageReadRepository extends JpaRepository<MessageRead, MessageRead.Id> {

    @Query("SELECT mr.id.messageId FROM MessageRead mr WHERE mr.id.userId = :userId AND mr.message.team.id = :teamId")
    Set<UUID> findReadMessageIdsByUserAndTeam(@Param("userId") UUID userId, @Param("teamId") UUID teamId);
}
