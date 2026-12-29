package com.actor.work.agent;

import com.actor.integration.vcs.*;
import com.actor.work.task.Task;
import com.actor.work.task.TaskRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PushCodeServiceTest {

    @Test
    void pushedCodeCarriesTheTaskTitleAndTheAiMark() {
        UUID taskId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();
        TaskRepository tasks = mock();
        TaskAgentResultRepository results = mock();
        TaskAgentResultService resultService = mock();
        VcsConnectionRepository connections = mock();
        VcsClientFactory clients = mock();
        VcsClient client = mock();
        Task task = new Task();
        task.setTitle("Passwort-Reset");
        TaskAgentResult coder = new TaskAgentResult();
        coder.setResultType(AgentResultType.CODE_DIFF);
        VcsConnection connection = mock();
        when(connection.getRepoUrl()).thenReturn("https://github.com/acme/app");
        when(connection.getProvider()).thenReturn(VcsProvider.GITHUB);
        when(tasks.findById(taskId)).thenReturn(Optional.of(task));
        when(results.findByTaskIdAndAgentRole(taskId, AgentRole.CODER)).thenReturn(Optional.of(coder));
        when(resultService.parseMetadata(coder)).thenReturn(Map.of("vcsConnectionId", connectionId.toString(), "model", "claude-opus-5-5",
                "files", List.of(Map.of("path", "a.txt", "content", "x"))));
        when(connections.findById(connectionId)).thenReturn(Optional.of(connection));
        when(clients.getClient(connection)).thenReturn(client);
        when(results.save(any())).thenReturn(coder);

        new PushCodeService(tasks, results, resultService, connections, clients)
                .pushCode(taskId, new PushCodeRequest(null), UUID.randomUUID());

        ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
        verify(client).pushFiles(eq("https://github.com/acme/app"), any(), anyList(), message.capture());
        assertThat(message.getValue()).startsWith("feat: Passwort-Reset\n\n").endsWith("Assisted-by: ACTOR (claude-opus-5-5)");
    }
}
