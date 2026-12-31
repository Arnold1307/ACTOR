# Contract SprintContract

## create(UUID teamId, CreateSprintRequest req): SprintDto

- Requires: `#teamId != null`
- Requires: `#req != null`
- Requires: `#req.startDate != null`
- Requires: `#req.endDate != null`
- SPR-1 The team must exist: `ResourceNotFoundException` when `!@teamRepository.existsById(#teamId)`
- SPR-2 Start date must not be in the past: `IllegalArgumentException` when `@teamRepository.existsById(#teamId) and #req.startDate.isBefore(T(java.time.LocalDate).now())`
- SPR-3 End date must be after start date: `IllegalArgumentException` when `@teamRepository.existsById(#teamId) and !#req.endDate.isAfter(#req.startDate)`
- SPR-4 Sprint duration must be at least 3 days: `IllegalArgumentException` when `@teamRepository.existsById(#teamId) and T(java.time.temporal.ChronoUnit).DAYS.between(#req.startDate, #req.endDate) < 3`
- SPR-5 Sprint must not overlap non-completed sprints (inclusive borders): `IllegalArgumentException` when `@teamRepository.existsById(#teamId) and @sprintRepository.findByTeamIdOrderByStartDateDesc(#teamId).?[status.name() != 'COMPLETED' and !endDate.isBefore(#req.startDate) and !startDate.isAfter(#req.endDate)].size() > 0`
- SPR-6 Created sprint keeps team, range, and starts PLANNED: `#result != null and #result.teamId.equals(#teamId) and #result.startDate.equals(#req.startDate) and #result.endDate.equals(#req.endDate) and #result.status.name() == 'PLANNED'`
- SPR-7 Exactly one sprint is added for the team: `@sprintRepository.findByTeamIdOrderByStartDateDesc(#teamId).size() == old(@sprintRepository.findByTeamIdOrderByStartDateDesc(#teamId).size()) + 1`
