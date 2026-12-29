package com.actor.work.agent;

import com.actor.collaboration.document.DocumentRepository;
import com.actor.identity.user.UserService;
import com.actor.integration.mcp.McpConnectionRepository;
import com.actor.integration.mcp.McpToolExecutor;
import com.actor.integration.rag.RagContextBuilder;
import com.actor.llm.LlmClient;
import com.actor.llm.PromptBuilder;
import com.actor.shared.mapper.DtoMapper;
import com.actor.work.sprint.Sprint;
import com.actor.work.task.Task;
import com.actor.work.task.TaskColumn;
import com.actor.work.task.TaskRepository;
import com.actor.team.Team;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AgentMessageServiceTest {

    @Mock TaskRepository taskRepository;
    @Mock AgentRepository agentRepository;
    @Mock DocumentRepository documentRepository;
    @Mock LlmClient llmClient;
    @Mock PromptBuilder promptBuilder;
    @Mock RagContextBuilder ragContextBuilder;
    @Mock UserService userService;
    @Mock DtoMapper mapper;
    @Mock TaskAgentResultService agentResultService;
    @Mock PlatformTransactionManager txManager;
    @Mock com.fasterxml.jackson.databind.ObjectMapper objectMapper;
    @Mock McpConnectionRepository mcpConnectionRepository;
    @Mock McpToolExecutor mcpToolExecutor;
    @Mock AgentMemoryService agentMemoryService;

    AgentMessageService agentMessageService;

    UUID taskId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    UUID teamId = UUID.randomUUID();
    Task task;
    Agent agent;

    @BeforeEach
    void setUp() {
        Team team = new Team();
        team.setId(teamId);

        Sprint sprint = new Sprint();
        sprint.setTeam(team);

        task = new Task();
        task.setId(taskId);
        task.setTitle("Test Task");
        task.setDescription("A task description");
        task.setColumn(TaskColumn.ANALYST);
        task.setSprint(sprint);

        agent = new Agent();
        agent.setId(UUID.randomUUID());
        agent.setName("Analyst Agent");
        agent.setRole(AgentRole.ANALYST);
        agent.setSystemPrompt("You are an analyst.");
        agent.setModel("gpt-4");

        TransactionStatus status = mock(TransactionStatus.class);
        lenient().when(txManager.getTransaction(any(TransactionDefinition.class))).thenReturn(status);
        lenient().when(agentMemoryService.buildMemoryContext(any(), any())).thenReturn("");

        agentMessageService = new AgentMessageService(
                taskRepository, agentRepository, documentRepository,
                llmClient, promptBuilder, ragContextBuilder, userService, mapper,
                txManager, objectMapper, agentResultService,
                mcpConnectionRepository, mcpToolExecutor, agentMemoryService);
    }

    @Test
    void processMessage_savesAgentResult() {
        task.setSelectedAgent(agent);
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(mapper.toAgentRole(TaskColumn.ANALYST)).thenReturn(AgentRole.ANALYST);
        when(ragContextBuilder.retrieveContext(anyString(), eq(teamId), eq(5))).thenReturn("RAG");
        when(promptBuilder.buildSystemPrompt(anyString(), anyString())).thenReturn("system");
        when(promptBuilder.buildAgentPrompt(anyString(), anyString(), anyString())).thenReturn("prompt");
        when(userService.getLlmApiKey(userId)).thenReturn(null);
        when(userService.getLlmModel(userId)).thenReturn(null);
        when(llmClient.chat(any(), anyString(), anyString(), anyString())).thenReturn("response");
        TaskAgentResult result = new TaskAgentResult();
        when(agentResultService.upsertText(taskId, AgentRole.ANALYST, "response")).thenReturn(result);
        when(agentResultService.toDto(result)).thenReturn(new TaskAgentResultDto(null, null, null, null, null, null, null, null));

        agentMessageService.processMessage(taskId, "Help me", null, userId);

        verify(agentResultService).upsertText(taskId, AgentRole.ANALYST, "response");
    }

    @Test
    void processMessage_autoSelectsAgentByColumn() {
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(mapper.toAgentRole(TaskColumn.ANALYST)).thenReturn(AgentRole.ANALYST);
        when(agentRepository.findByRole(any())).thenReturn(Optional.of(agent));
        when(ragContextBuilder.retrieveContext(anyString(), eq(teamId), eq(5))).thenReturn("");
        when(promptBuilder.buildSystemPrompt(anyString(), anyString())).thenReturn("system");
        when(promptBuilder.buildAgentPrompt(anyString(), anyString(), anyString())).thenReturn("prompt");
        when(userService.getLlmApiKey(userId)).thenReturn(null);
        when(userService.getLlmModel(userId)).thenReturn(null);
        when(llmClient.chat(any(), anyString(), anyString(), anyString())).thenReturn("response");
        TaskAgentResult result = new TaskAgentResult();
        when(agentResultService.upsertText(any(), any(), any())).thenReturn(result);
        when(agentResultService.toDto(result)).thenReturn(null);

        agentMessageService.processMessage(taskId, "Help", null, userId);

        verify(agentRepository).findByRole(AgentRole.ANALYST);
    }

    @Test
    void processMessage_throwsWhenNoAgentAvailable() {
        task.setSelectedAgent(null);
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(mapper.toAgentRole(TaskColumn.ANALYST)).thenReturn(AgentRole.ANALYST);
        when(agentRepository.findByRole(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> agentMessageService.processMessage(taskId, "Help", null, userId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No agent available");
    }

    @Test
    void processMessage_usesAgentModelOverUserModel() {
        task.setSelectedAgent(agent);
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(mapper.toAgentRole(TaskColumn.ANALYST)).thenReturn(AgentRole.ANALYST);
        when(ragContextBuilder.retrieveContext(anyString(), eq(teamId), eq(5))).thenReturn("");
        when(promptBuilder.buildSystemPrompt(anyString(), anyString())).thenReturn("system");
        when(promptBuilder.buildAgentPrompt(anyString(), anyString(), anyString())).thenReturn("prompt");
        when(userService.getLlmApiKey(userId)).thenReturn(null);
        when(userService.getLlmModel(userId)).thenReturn("user-model");
        when(llmClient.chat(null, "gpt-4", "system", "prompt")).thenReturn("response");
        TaskAgentResult result = new TaskAgentResult();
        when(agentResultService.upsertText(any(), any(), any())).thenReturn(result);
        when(agentResultService.toDto(result)).thenReturn(null);

        agentMessageService.processMessage(taskId, "Help", null, userId);

        verify(llmClient).chat(null, "gpt-4", "system", "prompt");
    }
}
