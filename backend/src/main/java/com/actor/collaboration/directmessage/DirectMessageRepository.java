package com.actor.collaboration.directmessage;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DirectMessageRepository extends JpaRepository<DirectMessage, UUID> {

    @Query("""
        SELECT dm FROM DirectMessage dm
        WHERE dm.team.id = :teamId
          AND ((dm.sender.id = :userId1 AND dm.receiver.id = :userId2)
            OR (dm.sender.id = :userId2 AND dm.receiver.id = :userId1))
        ORDER BY dm.createdAt ASC
        """)
    List<DirectMessage> findConversation(
            @Param("teamId") UUID teamId,
            @Param("userId1") UUID userId1,
            @Param("userId2") UUID userId2);

    @Query("""
        SELECT dm FROM DirectMessage dm
        WHERE dm.team.id = :teamId
          AND (dm.sender.id = :userId OR dm.receiver.id = :userId)
          AND dm.createdAt = (
              SELECT MAX(dm2.createdAt) FROM DirectMessage dm2
              WHERE dm2.team.id = :teamId
                AND ((dm2.sender.id = dm.sender.id AND dm2.receiver.id = dm.receiver.id)
                  OR (dm2.sender.id = dm.receiver.id AND dm2.receiver.id = dm.sender.id))
          )
        ORDER BY dm.createdAt DESC
        """)
    List<DirectMessage> findLastMessagesPerConversation(
            @Param("teamId") UUID teamId,
            @Param("userId") UUID userId);

    @Query("""
        SELECT DISTINCT
          CASE WHEN dm.sender.id = :userId THEN dm.receiver.id ELSE dm.sender.id END
        FROM DirectMessage dm
        WHERE dm.team.id = :teamId
          AND (dm.sender.id = :userId OR dm.receiver.id = :userId)
        """)
    List<UUID> findConversationPartnerIds(
            @Param("teamId") UUID teamId,
            @Param("userId") UUID userId);

    Optional<DirectMessage> findFirstByTeamIdAndSenderIdOrTeamIdAndReceiverIdOrderByCreatedAtDesc(
            UUID teamId1, UUID senderId, UUID teamId2, UUID receiverId);
}
