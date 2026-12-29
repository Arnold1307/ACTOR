package com.actor.work.task;

import com.actor.work.task.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID> {
    List<Task> findBySprintId(UUID sprintId);
    List<Task> findByBacklogId(UUID backlogId);
    List<Task> findByAssigneeId(UUID assigneeId);
}
