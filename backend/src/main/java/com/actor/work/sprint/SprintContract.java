package com.actor.work.sprint;

import com.actor.shared.exception.ResourceNotFoundException;
import io.github.arnold1307.rulewright.Requires;
import io.github.arnold1307.rulewright.Rule;
import io.github.arnold1307.rulewright.ThrowsWhen;

import java.util.UUID;

/**
 * Business rules for creating sprints (mirrors client sprintValidation.ts and ADR-014).
 * Checked by SprintContractTest. Changed only on explicit request, never to make a test pass.
 */
public interface SprintContract {

    @Requires({"#teamId != null", "#req != null", "#req.startDate != null", "#req.endDate != null"})
    @ThrowsWhen(id = "SPR-1", text = "The team must exist",
            when = "!@teamRepository.existsById(#teamId)",
            exception = ResourceNotFoundException.class)
    @ThrowsWhen(id = "SPR-2", text = "Start date must not be in the past",
            when = "@teamRepository.existsById(#teamId) and #req.startDate.isBefore(T(java.time.LocalDate).now())",
            exception = IllegalArgumentException.class)
    @ThrowsWhen(id = "SPR-3", text = "End date must be after start date",
            when = "@teamRepository.existsById(#teamId) and !#req.endDate.isAfter(#req.startDate)",
            exception = IllegalArgumentException.class)
    @ThrowsWhen(id = "SPR-4", text = "Sprint duration must be at least 3 days",
            when = "@teamRepository.existsById(#teamId) and T(java.time.temporal.ChronoUnit).DAYS.between(#req.startDate, #req.endDate) < 3",
            exception = IllegalArgumentException.class)
    @ThrowsWhen(id = "SPR-5", text = "Sprint must not overlap non-completed sprints (inclusive borders)",
            when = "@teamRepository.existsById(#teamId)"
                    + " and @sprintRepository.findByTeamIdOrderByStartDateDesc(#teamId)"
                    + ".?[status.name() != 'COMPLETED' and !endDate.isBefore(#req.startDate) and !startDate.isAfter(#req.endDate)].size() > 0",
            exception = IllegalArgumentException.class)
    @Rule(id = "SPR-6", text = "Created sprint keeps team, range, and starts PLANNED",
            holds = "#result != null and #result.teamId.equals(#teamId)"
                    + " and #result.startDate.equals(#req.startDate)"
                    + " and #result.endDate.equals(#req.endDate)"
                    + " and #result.status.name() == 'PLANNED'")
    @Rule(id = "SPR-7", text = "Exactly one sprint is added for the team",
            old = "@sprintRepository.findByTeamIdOrderByStartDateDesc(#teamId).size()",
            holds = "@sprintRepository.findByTeamIdOrderByStartDateDesc(#teamId).size() == #old[0] + 1")
    SprintDto create(UUID teamId, CreateSprintRequest req);
}
