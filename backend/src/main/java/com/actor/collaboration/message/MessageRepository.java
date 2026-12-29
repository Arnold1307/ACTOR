package com.actor.collaboration.message;

import com.actor.collaboration.message.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface MessageRepository extends JpaRepository<Message, UUID> {

    List<Message> findByTeamIdOrderByCreatedAtAsc(UUID teamId);

    @Query("""
        SELECT COUNT(m) FROM Message m
        WHERE m.team.id = :teamId
          AND m.id NOT IN (
              SELECT mr.id.messageId FROM MessageRead mr WHERE mr.id.userId = :userId
          )
    """)
    long countUnread(@Param("teamId") UUID teamId, @Param("userId") UUID userId);
}
