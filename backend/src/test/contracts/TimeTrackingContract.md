# Contract TimeTrackingContract

## stop(UUID taskId, UUID entryId, UUID userId): TaskTimeEntryDto

- Requires: `#taskId != null`
- Requires: `#entryId != null`
- Requires: `#userId != null`
- TIME-1 The time entry must exist under the given task: `ResourceNotFoundException` when `@taskTimeEntryRepository.findById(#entryId).isEmpty() or @taskTimeEntryRepository.findById(#entryId).get().task == null or !#taskId.equals(@taskTimeEntryRepository.findById(#entryId).get().task.id)`
- TIME-2 Only the owner may stop a timer: `AccessDeniedException` when `@taskTimeEntryRepository.findById(#entryId).isPresent() and @taskTimeEntryRepository.findById(#entryId).get().task != null and #taskId.equals(@taskTimeEntryRepository.findById(#entryId).get().task.id) and (@taskTimeEntryRepository.findById(#entryId).get().user == null or !#userId.equals(@taskTimeEntryRepository.findById(#entryId).get().user.id))`
- TIME-3 An already stopped timer cannot be stopped again: `IllegalStateException` when `@taskTimeEntryRepository.findById(#entryId).isPresent() and @taskTimeEntryRepository.findById(#entryId).get().task != null and #taskId.equals(@taskTimeEntryRepository.findById(#entryId).get().task.id) and @taskTimeEntryRepository.findById(#entryId).get().user != null and #userId.equals(@taskTimeEntryRepository.findById(#entryId).get().user.id) and @taskTimeEntryRepository.findById(#entryId).get().endAt != null`
- TIME-4 Stopped timer is persisted inactive with end timestamp and matching IDs: `#result != null and !#result.active and #result.endAt != null and #result.id.equals(#entryId) and #result.taskId.equals(#taskId) and #result.userId.equals(#userId) and @taskTimeEntryRepository.findById(#entryId).get().endAt != null`
