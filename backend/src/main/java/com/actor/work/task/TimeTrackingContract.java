package com.actor.work.task;

import com.actor.shared.exception.ResourceNotFoundException;
import io.github.arnold1307.rulewright.Requires;
import io.github.arnold1307.rulewright.Rule;
import io.github.arnold1307.rulewright.ThrowsWhen;
import org.springframework.security.access.AccessDeniedException;

import java.util.UUID;

/**
 * Business rules for stopping task timers (ownership and task binding).
 * Checked by TimeTrackingContractTest. Changed only on explicit request, never to make a test pass.
 */
public interface TimeTrackingContract {

    @Requires({"#taskId != null", "#entryId != null", "#userId != null"})
    @ThrowsWhen(id = "TIME-1", text = "The time entry must exist under the given task",
            when = "@taskTimeEntryRepository.findById(#entryId).isEmpty()"
                    + " or @taskTimeEntryRepository.findById(#entryId).get().task == null"
                    + " or !#taskId.equals(@taskTimeEntryRepository.findById(#entryId).get().task.id)",
            exception = ResourceNotFoundException.class)
    @ThrowsWhen(id = "TIME-2", text = "Only the owner may stop a timer",
            when = "@taskTimeEntryRepository.findById(#entryId).isPresent()"
                    + " and @taskTimeEntryRepository.findById(#entryId).get().task != null"
                    + " and #taskId.equals(@taskTimeEntryRepository.findById(#entryId).get().task.id)"
                    + " and (@taskTimeEntryRepository.findById(#entryId).get().user == null"
                    + " or !#userId.equals(@taskTimeEntryRepository.findById(#entryId).get().user.id))",
            exception = AccessDeniedException.class)
    @ThrowsWhen(id = "TIME-3", text = "An already stopped timer cannot be stopped again",
            when = "@taskTimeEntryRepository.findById(#entryId).isPresent()"
                    + " and @taskTimeEntryRepository.findById(#entryId).get().task != null"
                    + " and #taskId.equals(@taskTimeEntryRepository.findById(#entryId).get().task.id)"
                    + " and @taskTimeEntryRepository.findById(#entryId).get().user != null"
                    + " and #userId.equals(@taskTimeEntryRepository.findById(#entryId).get().user.id)"
                    + " and @taskTimeEntryRepository.findById(#entryId).get().endAt != null",
            exception = IllegalStateException.class)
    @Rule(id = "TIME-4", text = "Stopped timer is persisted inactive with end timestamp and matching IDs",
            holds = "#result != null and !#result.active and #result.endAt != null"
                    + " and #result.id.equals(#entryId) and #result.taskId.equals(#taskId)"
                    + " and #result.userId.equals(#userId)"
                    + " and @taskTimeEntryRepository.findById(#entryId).get().endAt != null")
    TaskTimeEntryDto stop(UUID taskId, UUID entryId, UUID userId);
}
