package com.actor.work.sprint;

import com.actor.work.sprint.Sprint;
import com.actor.work.sprint.SprintStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SprintRepository extends JpaRepository<Sprint, UUID> {
    Optional<Sprint> findByTeamIdAndStatus(UUID teamId, SprintStatus status);
    List<Sprint> findByTeamIdOrderByStartDateDesc(UUID teamId);
    List<Sprint> findByStatusAndStartDateLessThanEqual(SprintStatus status, LocalDate date);
    List<Sprint> findByStatusAndEndDateLessThanEqual(SprintStatus status, LocalDate date);
    Optional<Sprint> findFirstByTeamIdAndStatusOrderByStartDateAsc(UUID teamId, SprintStatus status);
}
