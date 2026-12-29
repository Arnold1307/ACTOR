package com.actor.work.agent;

import com.actor.integration.vcs.VcsClient;
import com.actor.integration.vcs.VcsClientFactory;
import com.actor.integration.vcs.VcsConnection;
import com.actor.integration.vcs.VcsConnectionRepository;
import com.actor.integration.vcs.VcsProvider;
import com.actor.work.task.Task;
import com.actor.work.task.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PushCodeServiceTest {

    @Mock private TaskRepository taskRepository;
    @Mock private TaskAgentResultRepository resultRepository;
    @Mock private TaskAgentResultService resultService;
    @Mock private VcsConnectionRepository vcsConnectionRepository;
    @Mock private VcsClientFactory vcsClientFactory;
    @Mock private VcsClient client;

    @Test
    void pushedCodeCarriesTaskAndModel() {
        UUID taskId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();
        Task task = new Task();
        task.setId(taskId);
        task.setTitle("Retry einbauen");
        TaskAgentResult result = new TaskAgentResult();
        result.setResultType(AgentResultType.CODE_DIFF);
        VcsConnection connection = new VcsConnection();
        connection.setRepoUrl("https://github.com/acme/shop");
        connection.setProvider(VcsProvider.GITHUB);
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(resultRepository.findByTaskIdAndAgentRole(taskId, AgentRole.CODER)).thenReturn(Optional.of(result));
        when(resultService.parseMetadata(result)).thenReturn(Map.of(
                "vcsConnectionId", connectionId.toString(), "model", "claude-opus-5-5",
                "files", List.of(Map.of("path", "a.txt", "content", "a"))));
        when(vcsConnectionRepository.findById(connectionId)).thenReturn(Optional.of(connection));
        when(vcsClientFactory.getClient(connection)).thenReturn(client);

        new PushCodeService(taskRepository, resultRepository, resultService, vcsConnectionRepository, vcsClientFactory)
                .pushCode(taskId, new PushCodeRequest(null), UUID.randomUUID());

        ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
        verify(client).pushFiles(eq("https://github.com/acme/shop"), any(), message.capture(), anyList());
        assertThat(message.getValue()).contains("Task-Ref: " + taskId, "Assisted-by: ACTOR (claude-opus-5-5)");
    }
}
