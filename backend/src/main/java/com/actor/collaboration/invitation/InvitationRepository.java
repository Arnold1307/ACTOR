package com.actor.collaboration.invitation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface InvitationRepository extends JpaRepository<TeamInvitation, UUID> {
    Optional<TeamInvitation> findByToken(UUID token);
    boolean existsByTeamIdAndEmailAndAcceptedAtIsNull(UUID teamId, String email);
}
