package com.actor.work.agent;

import com.actor.collaboration.document.DocumentRepository;
import com.actor.identity.user.UserService;
import com.actor.shared.config.AnthropicConfig;
import com.actor.integration.rag.RagContextBuilder;
import com.actor.integration.vcs.*;
import com.actor.llm.LlmClient;
import com.actor.llm.PromptBuilder;
import com.actor.shared.service.EncryptionService;
import com.actor.work.sprint.Sprint;
import com.actor.work.task.*;
import com.actor.team.Team;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CoderAgentServiceTest {

    @Mock TaskRepository taskRepository;
    @Mock AgentRepository agentRepository;
    @Mock VcsConnectionRepository vcsConnectionRepository;
    @Mock VcsClientFactory vcsClientFactory;
    @Mock EncryptionService encryptionService;
    @Mock DocumentRepository documentRepository;
    @Mock LlmClient llmClient;
    @Mock PromptBuilder promptBuilder;
    @Mock RagContextBuilder ragContextBuilder;
    @Mock UserService userService;
    @Mock TaskAgentResultService agentResultService;
    @Mock AnthropicConfig llmConfig;
    @Mock VcsClient vcsClient;

    @InjectMocks
    CoderAgentService coderAgentService;

    UUID taskId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    UUID teamId = UUID.randomUUID();
    Task task;
    Agent coderAgent;
    VcsConnection vcsConn;

    @BeforeEach
    void setUp() {
        Team team = new Team();
        team.setId(teamId);

        Sprint sprint = new Sprint();
        sprint.setTeam(team);

        task = new Task();
        task.setId(taskId);
        task.setTitle("Add feature X");
        task.setDescription("Implement the new feature");
        task.setSprint(sprint);
        task.setDesignApproved(true);

        coderAgent = new Agent();
        coderAgent.setId(UUID.randomUUID());
        coderAgent.setName("Coder");
        coderAgent.setRole(AgentRole.CODER);
        coderAgent.setSystemPrompt("You are a coder.");

        vcsConn = new VcsConnection();
        vcsConn.setId(UUID.randomUUID());
        vcsConn.setRepoUrl("https://github.com/owner/repo");
        vcsConn.setDefaultBranch("main");
        vcsConn.setAccessToken("encrypted-token");
        vcsConn.setProvider(VcsProvider.GITHUB);
    }

    @Test
    void executeCoderAction_throwsWhenProjectPathMissing() {
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(agentRepository.findByRole(AgentRole.CODER)).thenReturn(Optional.of(coderAgent));

        CoderActionRequest req = new CoderActionRequest(vcsConn.getId(), null, null, null, null);
        assertThatThrownBy(() -> coderAgentService.executeCoderAction(taskId, req, userId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Kein Projektpfad");
    }

    @Test
    void executeCoderAction_throwsWhenVcsConnectivityFails() {
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(agentRepository.findByRole(AgentRole.CODER)).thenReturn(Optional.of(coderAgent));
        when(vcsConnectionRepository.findById(vcsConn.getId())).thenReturn(Optional.of(vcsConn));
        when(encryptionService.decrypt("encrypted-token")).thenReturn("plain-token");
        when(vcsClientFactory.getClient(VcsProvider.GITHUB, "plain-token")).thenReturn(vcsClient);
        when(vcsClient.testConnection(anyString(), anyString())).thenReturn(false);

        CoderActionRequest req = new CoderActionRequest(vcsConn.getId(), null, "/home/project", null, null);
        assertThatThrownBy(() -> coderAgentService.executeCoderAction(taskId, req, userId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("VCS-Verbindung fehlgeschlagen");
    }

    @Test
    void executeCoderAction_savesCodeDiffOnSuccess() {
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(agentRepository.findByRole(AgentRole.CODER)).thenReturn(Optional.of(coderAgent));
        when(vcsConnectionRepository.findById(vcsConn.getId())).thenReturn(Optional.of(vcsConn));
        when(encryptionService.decrypt("encrypted-token")).thenReturn("plain-token");
        when(vcsClientFactory.getClient(VcsProvider.GITHUB, "plain-token")).thenReturn(vcsClient);
        when(vcsClient.testConnection(anyString(), anyString())).thenReturn(true);
        when(ragContextBuilder.retrieveContext(anyString(), eq(teamId), eq(5))).thenReturn("");
        when(promptBuilder.buildSystemPrompt(anyString(), anyString())).thenReturn("system");
        when(promptBuilder.buildCoderPrompt(anyString(), anyString(), any(), any(), anyString())).thenReturn("prompt");
        when(userService.getLlmApiKey(userId)).thenReturn("key");
        when(userService.getLlmModel(userId)).thenReturn("model");
        when(llmClient.chat(any(), any(), anyString(), anyString()))
                .thenReturn("```java:src/App.java\npublic class App {}\n```");
        when(agentResultService.upsertWithMetadata(any(), any(), any(), any()))
                .thenReturn(new TaskAgentResult());

        CoderActionRequest req = new CoderActionRequest(vcsConn.getId(), "feature", "/home/project", "build X", null);
        var result = coderAgentService.executeCoderAction(taskId, req, userId);

        verify(agentResultService).upsertWithMetadata(eq(taskId), eq(AgentRole.CODER), eq(AgentResultType.CODE_DIFF), any());
        assert result.message().contains("1 Datei");
    }

    @Test
    void executeCoderAction_throwsWhenNoVcsConnection() {
        task.setSprint(null);
        task.setBacklog(null);
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(agentRepository.findByRole(AgentRole.CODER)).thenReturn(Optional.of(coderAgent));

        CoderActionRequest req = new CoderActionRequest(null, null, "/home/project", null, null);
        assertThatThrownBy(() -> coderAgentService.executeCoderAction(taskId, req, userId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Kein Projekt konfiguriert");
    }

    @Test
    void executeCoderAction_throwsWhenDesignNotApproved() {
        task.setDesignApproved(false);
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(agentResultService.getForTaskAndRole(taskId, AgentRole.ARCHITECT)).thenReturn(null);

        CoderActionRequest req = new CoderActionRequest(vcsConn.getId(), null, "/home/project", null, null);
        assertThatThrownBy(() -> coderAgentService.executeCoderAction(taskId, req, userId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Design-Freigabe erforderlich");
    }
}
