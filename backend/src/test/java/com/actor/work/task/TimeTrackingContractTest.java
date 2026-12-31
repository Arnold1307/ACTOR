package com.actor.work.task;

import com.actor.identity.user.User;
import com.actor.identity.user.UserRepository;
import io.github.arnold1307.rulewright.ContractAutoConfiguration;
import io.github.arnold1307.rulewright.test.ContractApproval;
import io.github.arnold1307.rulewright.test.ContractTest;
import io.github.arnold1307.rulewright.test.TestValueSource;
import org.springframework.aop.framework.autoproxy.InfrastructureAdvisorAutoProxyCreator;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

import java.lang.reflect.Proxy;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.mock;

@SpringBootTest(classes = {TimeTrackingContractTest.Config.class})
class TimeTrackingContractTest {

    private static final UUID TASK_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER_TASK_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID OWNER_ID = UUID.fromString("00000000-0000-0000-0000-000000000010");
    private static final UUID OTHER_USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000011");
    private static final UUID RUNNING_ENTRY_ID = UUID.fromString("00000000-0000-0000-0000-000000000100");
    private static final UUID STOPPED_ENTRY_ID = UUID.fromString("00000000-0000-0000-0000-000000000101");
    private static final UUID UNKNOWN_ENTRY_ID = UUID.fromString("00000000-0000-0000-0000-000000000199");

    @Configuration(proxyBeanMethods = false)
    @Import(ContractAutoConfiguration.class)
    static class Config {
        @Bean
        static InfrastructureAdvisorAutoProxyCreator rulewrightAutoProxyCreator() {
            var creator = new InfrastructureAdvisorAutoProxyCreator();
            creator.setProxyTargetClass(true);
            return creator;
        }

        @Bean
        Map<UUID, TaskTimeEntry> entryStore() {
            Task task = new Task();
            task.setId(TASK_ID);
            User owner = new User();
            owner.setId(OWNER_ID);
            owner.setUsername("owner");

            TaskTimeEntry running = new TaskTimeEntry();
            ReflectionTestUtils.setField(running, "id", RUNNING_ENTRY_ID);
            running.setTask(task);
            running.setUser(owner);
            running.setStartAt(Instant.now().minusSeconds(120));

            TaskTimeEntry stopped = new TaskTimeEntry();
            ReflectionTestUtils.setField(stopped, "id", STOPPED_ENTRY_ID);
            stopped.setTask(task);
            stopped.setUser(owner);
            stopped.setStartAt(Instant.now().minusSeconds(300));
            stopped.setEndAt(Instant.now().minusSeconds(60));

            Map<UUID, TaskTimeEntry> store = new LinkedHashMap<>();
            store.put(RUNNING_ENTRY_ID, running);
            store.put(STOPPED_ENTRY_ID, stopped);
            return store;
        }

        @Bean
        TaskTimeEntryRepository taskTimeEntryRepository(Map<UUID, TaskTimeEntry> entryStore) {
            return (TaskTimeEntryRepository) Proxy.newProxyInstance(
                    TaskTimeEntryRepository.class.getClassLoader(),
                    new Class<?>[]{TaskTimeEntryRepository.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "findById" -> Optional.ofNullable(entryStore.get(args[0]));
                        case "save" -> {
                            TaskTimeEntry entry = (TaskTimeEntry) args[0];
                            entryStore.put(entry.getId(), entry);
                            yield entry;
                        }
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "equals" -> proxy == args[0];
                        case "toString" -> "InMemoryTaskTimeEntryRepository";
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        }

        @Bean
        PlatformTransactionManager transactionManager(Map<UUID, TaskTimeEntry> entryStore) {
            return new AbstractPlatformTransactionManager() {
                @Override
                protected Object doGetTransaction() throws TransactionException {
                    Map<UUID, Instant> endTimes = new LinkedHashMap<>();
                    entryStore.forEach((id, entry) -> endTimes.put(id, entry.getEndAt()));
                    return endTimes;
                }

                @Override
                protected void doBegin(Object transaction, TransactionDefinition definition) {
                    // snapshot already captured in doGetTransaction
                }

                @Override
                protected void doCommit(DefaultTransactionStatus status) {
                    // keep changes on commit
                }

                @Override
                @SuppressWarnings("unchecked")
                protected void doRollback(DefaultTransactionStatus status) {
                    Map<UUID, Instant> endTimes = (Map<UUID, Instant>) status.getTransaction();
                    endTimes.forEach((id, endAt) -> entryStore.get(id).setEndAt(endAt));
                }
            };
        }

        @Bean
        TimeTrackingService timeTrackingService(TaskTimeEntryRepository taskTimeEntryRepository) {
            return new TimeTrackingService(
                    taskTimeEntryRepository,
                    mock(TaskRepository.class),
                    mock(UserRepository.class));
        }

        /** Negative example: allows another user to stop someone else's timer. */
        @Bean(defaultCandidate = false)
        TimeTrackingContract allowsForeignStop(TaskTimeEntryRepository taskTimeEntryRepository) {
            return (taskId, entryId, userId) -> {
                TaskTimeEntry entry = taskTimeEntryRepository.findById(entryId)
                        .filter(e -> e.getTask() != null && taskId.equals(e.getTask().getId()))
                        .orElseThrow(() -> new com.actor.shared.exception.ResourceNotFoundException("Time entry not found"));
                if (entry.getEndAt() != null) {
                    throw new IllegalStateException("Timer already stopped");
                }
                entry.setEndAt(Instant.now());
                TaskTimeEntry saved = taskTimeEntryRepository.save(entry);
                return new TaskTimeEntryDto(saved.getId(), saved.getTask().getId(),
                        saved.getUser().getId(), saved.getUser().getUsername(),
                        saved.getStartAt(), saved.getEndAt(), saved.durationSeconds(), false);
            };
        }
    }

    @TestValueSource
    List<UUID> ids() {
        return List.of(TASK_ID, TASK_ID, OTHER_TASK_ID,
                OWNER_ID, OWNER_ID, OTHER_USER_ID,
                RUNNING_ENTRY_ID, RUNNING_ENTRY_ID, STOPPED_ENTRY_ID, UNKNOWN_ENTRY_ID);
    }

    @ContractApproval(TimeTrackingContract.class)
    void contractIsApproved() {}

    @ContractTest(value = TimeTrackingContract.class, bean = "timeTrackingService")
    void timeTrackingKeepsContract() {}

    @ContractTest(value = TimeTrackingContract.class, bean = "allowsForeignStop", expectViolation = true)
    void contractDetectsForeignStop() {}
}
