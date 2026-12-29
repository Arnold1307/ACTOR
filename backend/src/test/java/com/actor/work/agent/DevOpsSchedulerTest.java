package com.actor.work.agent;

import com.actor.integration.vcs.VcsClient;
import com.actor.integration.vcs.VcsClientFactory;
import com.actor.integration.vcs.VcsConnection;
import com.actor.integration.vcs.VcsConnectionRepository;
import com.actor.integration.vcs.VcsProvider;
import com.actor.work.task.Task;
import com.actor.work.task.TaskColumn;
import com.actor.work.task.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DevOpsSchedulerTest {

    @Mock private TaskAgentResultRepository resultRepository;
    @Mock private TaskAgentResultService resultService;
    @Mock private TaskRepository taskRepository;
    @Mock private VcsConnectionRepository connectionRepository;
    @Mock private VcsClientFactory clientFactory;
    @Mock private AgentProactiveChatService chat;
    @Mock private VcsClient client;
    @Mock(answer = Answers.RETURNS_DEEP_STUBS) private Task task;

    @Test
    void aFailedPipelineIsReportedOnce() {
        poll("OPEN", null, "OPEN", "FAILED");
        verify(chat).notify(eq(task), eq(AgentRole.DEVOPS), contains("PR #7"));
    }

    @Test
    void aPipelineThatStillFailsIsNotReportedAgain() {
        poll("OPEN", "FAILED", "OPEN", "FAILED");
        verify(chat, never()).notify(any(), any(), any());
    }

    @Test
    void aTaskMergedBeforeItsPipelineEndedFinishesLater() {
        poll("MERGED", "RUNNING", "MERGED", "SUCCESS");
        verify(task).setColumn(TaskColumn.FINISH);
    }

    @Test
    void aMergedRequestWithFinishedPipelineIsNotPolled() {
        poll("MERGED", "SUCCESS", "MERGED", "SUCCESS");
        verify(client, never()).getPullRequestInfo(any(), anyInt());
    }

    private void poll(String status, String pipeline, String newStatus, String newPipeline) {
        Map<String, Object> meta = new HashMap<>(Map.of(
                "prStatus", status, "prNumber", 7, "branchName", "b", "vcsProvider", "GITHUB"));
        meta.put("pipelineStatus", pipeline);
        TaskAgentResult result = new TaskAgentResult();
        result.setTask(task);
        VcsConnection connection = new VcsConnection();
        connection.setProvider(VcsProvider.GITHUB);
        when(resultRepository.findAllPrStatusResults()).thenReturn(List.of(result));
        when(resultService.parseMetadata(result)).thenReturn(meta);
        lenient().when(connectionRepository.findByTeamIdAndIsActiveTrue(any())).thenReturn(List.of(connection));
        lenient().when(clientFactory.getClient(connection)).thenReturn(client);
        lenient().when(client.getPullRequestInfo(any(), eq(7)))
                .thenReturn(new VcsClient.PrInfo(newStatus, newPipeline, null, null));

        new DevOpsScheduler(resultRepository, resultService, taskRepository, connectionRepository, clientFactory, chat)
                .pollOpenPullRequests();
    }
}
