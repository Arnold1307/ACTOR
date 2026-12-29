package com.actor.identity.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface UserAbsenceRepository extends JpaRepository<UserAbsence, UUID> {
    List<UserAbsence> findByUserIdOrderByStartDateAsc(UUID userId);
}
