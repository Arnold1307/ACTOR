package com.actor.work.agent;

import com.actor.identity.user.UserService;
import com.actor.integration.vcs.*;
import com.actor.llm.LlmClient;
import com.actor.team.Team;
import com.actor.work.sprint.Sprint;
import com.actor.work.task.Task;
import com.actor.work.task.TaskRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** No push path of ACTOR reaches the default branch: code, docs, and the automatic docs push. */
class PushTargetTest {

    private static final String REPO = "https://github.com/acme/app";

    private final UUID taskId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final TaskRepository tasks = mock();
    private final TaskAgentResultRepository results = mock();
    private final TaskAgentResultService resultService = mock();
    private final VcsConnectionRepository connections = mock();
    private final VcsClientFactory clients = mock();
    private final VcsClient client = mock();
    private final TaskAgentResult coder = new TaskAgentResult();
    private final TaskAgentResult docs = new TaskAgentResult();
    private final PushCodeService service =
            new PushCodeService(tasks, results, resultService, connections, clients);

    @BeforeEach
    void setUp() {
        Team team = mock();
        when(team.getId()).thenReturn(UUID.randomUUID());
        Sprint sprint = new Sprint();
        sprint.setTeam(team);
        Task task = mock();
        when(task.getId()).thenReturn(taskId);
        when(task.getTitle()).thenReturn("Passwort-Reset");
        when(task.getSprint()).thenReturn(sprint);
        VcsConnection connection = mock();
        when(connection.getRepoUrl()).thenReturn(REPO);
        when(connection.getProvider()).thenReturn(VcsProvider.GITHUB);
        when(connection.getDefaultBranch()).thenReturn("develop");
        coder.setResultType(AgentResultType.CODE_DIFF);

        when(tasks.findById(taskId)).thenReturn(Optional.of(task));
        when(results.findByTaskIdAndAgentRole(taskId, AgentRole.CODER)).thenReturn(Optional.of(coder));
        when(results.findByTaskIdAndAgentRole(taskId, AgentRole.AI_KNOWLEDGE_BASE)).thenReturn(Optional.of(docs));
        when(results.save(any())).thenAnswer(call -> call.getArgument(0));
        when(connections.findByTeamIdAndUserIdAndIsActiveTrue(any(), eq(userId))).thenReturn(List.of(connection));
        when(clients.getClient(connection)).thenReturn(client);
        when(client.getDefaultBranch(REPO)).thenReturn("trunk");
        coderMeta(null);
        docsMeta("actor/task-1");
    }

    @Test
    void codeIsNotPushedToADefaultBranch() {
        for (String branch : List.of("main", "develop", "trunk", "x/../main")) {
            assertThatThrownBy(() -> service.pushCode(taskId, new PushCodeRequest(branch), userId))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        nothingPushed();
    }

    @Test
    void docsAreNotPushedToADefaultBranch() {
        assertThatThrownBy(() -> service.pushDocs(taskId, new PushDocsRequest("main"), userId))
                .isInstanceOf(IllegalArgumentException.class);
        docsMeta("trunk");
        assertThatThrownBy(() -> service.pushDocs(taskId, null, userId))
                .isInstanceOf(IllegalArgumentException.class);
        nothingPushed();
    }

    @Test
    void ownBranchesStillWork() {
        service.pushCode(taskId, new PushCodeRequest(" feature/reset "), userId);
        verify(client).createBranch(REPO, "feature/reset", "develop");
        verify(client).pushFiles(eq(REPO), eq("feature/reset"), anyList(), anyString());

        service.pushDocs(taskId, null, userId);
        verify(client).pushFiles(eq(REPO), eq("actor/task-1"), anyList(), anyString());
        ArgumentCaptor<Map<String, Object>> meta = ArgumentCaptor.captor();
        verify(resultService, org.mockito.Mockito.atLeastOnce()).toJson(meta.capture());
        assertThat(meta.getValue()).containsEntry("branchUrl", REPO + "/tree/actor/task-1");
    }

    @Test
    void automaticDocsPushStaysPendingInsteadOfReachingADefaultBranch() {
        coderMeta("main");
        assertThat(runKnowledgeBase()).containsEntry("status", "PENDING").doesNotContainKey("branchUrl");
        nothingPushed();
    }

    @Test
    void automaticDocsPushUsesTheCoderBranch() {
        coderMeta("actor/task-1");
        assertThat(runKnowledgeBase()).containsEntry("status", "PUSHED")
                .containsEntry("branchUrl", REPO + "/tree/actor/task-1");
        verify(client).pushFiles(eq(REPO), eq("actor/task-1"), anyList(), anyString());
    }

    private Map<String, Object> runKnowledgeBase() {
        AgentRepository agents = mock();
        Agent agent = mock();
        LlmClient llm = mock();
        when(agent.getModel()).thenReturn("m");
        when(agents.findByRole(AgentRole.AI_KNOWLEDGE_BASE)).thenReturn(Optional.of(agent));
        when(llm.chat(any(), any(), any(), any())).thenReturn(
                "{\"docFiles\":[{\"path\":\"project.md\",\"changeType\":\"MODIFIED\",\"newContent\":\"x\"}]}");
        new KnowledgeBaseService(tasks, agents, results, llm, mock(UserService.class), resultService,
                new ObjectMapper(), connections, clients).execute(taskId, userId);
        ArgumentCaptor<Map<String, Object>> meta = ArgumentCaptor.captor();
        verify(resultService).upsertWithMetadata(eq(taskId), eq(AgentRole.AI_KNOWLEDGE_BASE),
                eq(AgentResultType.DOC_CHANGES), meta.capture());
        return meta.getValue();
    }

    private void coderMeta(String branch) {
        Map<String, Object> meta = new java.util.HashMap<>();
        meta.put("branchName", branch);
        meta.put("files", List.of(Map.of("path", "a.txt", "content", "x")));
        when(resultService.parseMetadata(coder)).thenReturn(meta);
    }

    private void docsMeta(String branch) {
        when(resultService.parseMetadata(docs)).thenReturn(Map.of("coderBranchName", branch,
                "docFiles", List.of(Map.of("path", "project.md", "changeType", "MODIFIED", "newContent", "x"))));
    }

    private void nothingPushed() {
        verify(client, never()).createBranch(any(), any(), any());
        verify(client, never()).pushFiles(any(), any(), any(), any());
    }
}
