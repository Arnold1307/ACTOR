package com.actor.work.task;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaskTimeEntryRepository extends JpaRepository<TaskTimeEntry, UUID> {
    List<TaskTimeEntry> findByTaskIdOrderByStartAtDesc(UUID taskId);
    List<TaskTimeEntry> findByUserIdOrderByStartAtDesc(UUID userId);

    Optional<TaskTimeEntry> findByTaskIdAndUserIdAndEndAtIsNull(UUID taskId, UUID userId);

    @Query(value = "SELECT COALESCE(SUM(EXTRACT(EPOCH FROM (COALESCE(end_at, NOW()) - start_at))), 0) FROM task_time_entries WHERE task_id = :taskId", nativeQuery = true)
    long sumSecondsForTask(@Param("taskId") UUID taskId);
}
