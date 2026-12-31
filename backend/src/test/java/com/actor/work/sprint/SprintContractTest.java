package com.actor.work.sprint;

import com.actor.shared.mapper.DtoMapper;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import com.actor.work.backlog.BacklogRepository;
import com.actor.work.task.TaskRepository;
import io.github.arnold1307.rulewright.ContractAutoConfiguration;
import io.github.arnold1307.rulewright.test.ContractApproval;
import io.github.arnold1307.rulewright.test.ContractTest;
import io.github.arnold1307.rulewright.test.TestValueSource;
import org.springframework.aop.framework.autoproxy.InfrastructureAdvisorAutoProxyCreator;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.mock;

@SpringBootTest(classes = {SprintContractTest.Config.class})
class SprintContractTest {

    private static final UUID TEAM_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID UNKNOWN_TEAM_ID = UUID.fromString("00000000-0000-0000-0000-000000000099");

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
        Team team() {
            Team t = new Team();
            t.setId(TEAM_ID);
            t.setName("Contract Team");
            return t;
        }

        @Bean
        List<Sprint> sprintStore(Team team) {
            List<Sprint> store = new ArrayList<>();
            LocalDate today = LocalDate.now();
            Sprint active = new Sprint();
            active.setId(UUID.fromString("00000000-0000-0000-0000-000000000010"));
            active.setTeam(team);
            active.setName("Active");
            active.setStartDate(today.plusDays(10));
            active.setEndDate(today.plusDays(20));
            active.setStatus(SprintStatus.ACTIVE);
            store.add(active);

            Sprint completed = new Sprint();
            completed.setId(UUID.fromString("00000000-0000-0000-0000-000000000011"));
            completed.setTeam(team);
            completed.setName("Completed");
            completed.setStartDate(today.plusDays(30));
            completed.setEndDate(today.plusDays(40));
            completed.setStatus(SprintStatus.COMPLETED);
            store.add(completed);
            return store;
        }

        @Bean
        TeamRepository teamRepository(Team team) {
            return (TeamRepository) Proxy.newProxyInstance(
                    TeamRepository.class.getClassLoader(),
                    new Class<?>[]{TeamRepository.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "existsById" -> TEAM_ID.equals(args[0]);
                        case "findById" -> TEAM_ID.equals(args[0]) ? Optional.of(team) : Optional.empty();
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "equals" -> proxy == args[0];
                        case "toString" -> "InMemoryTeamRepository";
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        }

        @Bean
        SprintRepository sprintRepository(List<Sprint> sprintStore) {
            return (SprintRepository) Proxy.newProxyInstance(
                    SprintRepository.class.getClassLoader(),
                    new Class<?>[]{SprintRepository.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "findByTeamIdOrderByStartDateDesc" -> sprintStore.stream()
                                .filter(s -> args[0].equals(s.getTeam().getId()))
                                .toList();
                        case "save" -> {
                            Sprint s = (Sprint) args[0];
                            if (s.getId() == null) {
                                s.setId(UUID.randomUUID());
                            }
                            sprintStore.removeIf(existing -> s.getId().equals(existing.getId()));
                            sprintStore.add(s);
                            yield s;
                        }
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "equals" -> proxy == args[0];
                        case "toString" -> "InMemorySprintRepository";
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        }

        @Bean
        PlatformTransactionManager transactionManager(List<Sprint> sprintStore) {
            return new AbstractPlatformTransactionManager() {
                @Override
                protected Object doGetTransaction() throws TransactionException {
                    return new ArrayList<>(sprintStore);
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
                    List<Sprint> snapshot = (List<Sprint>) status.getTransaction();
                    sprintStore.clear();
                    sprintStore.addAll(snapshot);
                }
            };
        }

        @Bean
        SprintService sprintService(SprintRepository sprintRepository, TeamRepository teamRepository) {
            return new SprintService(
                    sprintRepository,
                    teamRepository,
                    mock(TaskRepository.class),
                    mock(BacklogRepository.class),
                    mock(SprintDocumentService.class),
                    new DtoMapper());
        }

        /** Negative example: skips the overlap check when creating a sprint. */
        @Bean(defaultCandidate = false)
        SprintContract allowsOverlap(SprintRepository sprintRepository, TeamRepository teamRepository) {
            DtoMapper mapper = new DtoMapper();
            return (teamId, req) -> {
                Team team = teamRepository.findById(teamId)
                        .orElseThrow(() -> new com.actor.shared.exception.ResourceNotFoundException("Team not found"));
                Sprint sprint = new Sprint();
                sprint.setTeam(team);
                sprint.setName(req.name());
                sprint.setGoal(req.goal());
                sprint.setStartDate(req.startDate());
                sprint.setEndDate(req.endDate());
                return mapper.toSprintDto(sprintRepository.save(sprint));
            };
        }
    }

    @TestValueSource
    List<UUID> teamIds() {
        return List.of(TEAM_ID, TEAM_ID, TEAM_ID, UNKNOWN_TEAM_ID);
    }

    @TestValueSource
    List<CreateSprintRequest> requests() {
        LocalDate today = LocalDate.now();
        return List.of(
                new CreateSprintRequest("Past", null, today.minusDays(1), today.plusDays(10)),
                new CreateSprintRequest("SameDay", null, today.plusDays(1), today.plusDays(1)),
                new CreateSprintRequest("TooShort", null, today.plusDays(1), today.plusDays(3)),
                new CreateSprintRequest("OverlapsActive", null, today.plusDays(15), today.plusDays(25)),
                new CreateSprintRequest("TouchesActive", null, today.plusDays(20), today.plusDays(26)),
                new CreateSprintRequest("OverlapsCompleted", null, today.plusDays(32), today.plusDays(38)),
                new CreateSprintRequest("ValidBefore", "Goal", today, today.plusDays(5)),
                new CreateSprintRequest("ValidAfter", "Goal", today.plusDays(21), today.plusDays(28))
        );
    }

    @ContractApproval(SprintContract.class)
    void contractIsApproved() {}

    @ContractTest(value = SprintContract.class, bean = "sprintService")
    void sprintServiceKeepsContract() {}

    @ContractTest(value = SprintContract.class, bean = "allowsOverlap", expectViolation = true)
    void contractDetectsOverlapBypass() {}
}
