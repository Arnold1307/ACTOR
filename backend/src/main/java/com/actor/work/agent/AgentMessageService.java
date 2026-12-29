package com.actor.work.agent;

import com.actor.collaboration.document.Document;
import com.actor.collaboration.document.DocumentRepository;
import com.actor.work.task.Task;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.llm.LlmClient;
import com.actor.llm.PromptBuilder;
import com.actor.integration.mcp.McpConnection;
import com.actor.integration.mcp.McpConnectionRepository;
import com.actor.integration.mcp.McpToolDefinition;
import com.actor.integration.mcp.McpToolExecutor;
import com.actor.integration.rag.RagContextBuilder;
import com.actor.work.task.TaskRepository;
import com.actor.identity.user.UserService;
import com.actor.shared.mapper.DtoMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.LinkedHashMap;

@Service
public class AgentMessageService {

    private static final Logger log = LoggerFactory.getLogger(AgentMessageService.class);
    private static final int MAX_DOC_CHARS = 3000;

    private final TaskRepository taskRepository;
    private final AgentRepository agentRepository;
    private final DocumentRepository documentRepository;
    private final LlmClient llmClient;
    private final PromptBuilder promptBuilder;
    private final RagContextBuilder ragContextBuilder;
    private final UserService userService;
    private final DtoMapper mapper;
    private final TransactionTemplate txTemplate;
    private final ObjectMapper objectMapper;
    private final TaskAgentResultService agentResultService;
    private final McpConnectionRepository mcpConnectionRepository;
    private final McpToolExecutor mcpToolExecutor;
    private final AgentMemoryService agentMemoryService;

    public AgentMessageService(TaskRepository taskRepository,
                                AgentRepository agentRepository, DocumentRepository documentRepository,
                                LlmClient llmClient, PromptBuilder promptBuilder,
                                RagContextBuilder ragContextBuilder, UserService userService, DtoMapper mapper,
                                PlatformTransactionManager txManager, ObjectMapper objectMapper,
                                TaskAgentResultService agentResultService,
                                McpConnectionRepository mcpConnectionRepository,
                                McpToolExecutor mcpToolExecutor,
                                AgentMemoryService agentMemoryService) {
        this.taskRepository = taskRepository;
        this.agentRepository = agentRepository;
        this.documentRepository = documentRepository;
        this.llmClient = llmClient;
        this.promptBuilder = promptBuilder;
        this.ragContextBuilder = ragContextBuilder;
        this.userService = userService;
        this.mapper = mapper;
        this.txTemplate = new TransactionTemplate(txManager);
        this.objectMapper = objectMapper;
        this.agentResultService = agentResultService;
        this.mcpConnectionRepository = mcpConnectionRepository;
        this.mcpToolExecutor = mcpToolExecutor;
        this.agentMemoryService = agentMemoryService;
    }

    private record StreamCtx(String systemPrompt, String userPrompt, String apiKey, String model,
                              AgentRole agentRole, UUID teamId, List<McpConnection> mcpConnections) {}

    @Async
    public void processMessageStream(UUID taskId, String userMessage, List<UUID> documentIds,
                                     UUID userId, SseEmitter emitter) {
        emitter.onTimeout(emitter::complete);

        // 1. Load all context within a short transaction
        StreamCtx ctx;
        try {
            ctx = txTemplate.execute(status -> buildStreamCtx(taskId, userMessage, documentIds, userId));
        } catch (Exception e) {
            log.error("Failed to prepare agent stream context", e);
            sendSseError(emitter, "Agent oder Task nicht gefunden");
            return;
        }

        // 2. Stream LLM tokens (or use tool-use path if MCP connections exist)
        StringBuilder fullResponse = new StringBuilder();
        try {
            List<McpToolDefinition> toolDefs = mcpToolExecutor.buildDefinitions(ctx.mcpConnections());
            if (!toolDefs.isEmpty()) {
                // Tool-use path: non-streaming, emit result as single token chunk
                List<McpConnection> conns = ctx.mcpConnections();
                String result = llmClient.chatWithTools(ctx.apiKey(), ctx.model(), ctx.systemPrompt(),
                        ctx.userPrompt(), toolDefs,
                        (name, inputJson) -> mcpToolExecutor.execute(name, inputJson, conns));
                fullResponse.append(result);
                emitter.send(SseEmitter.event().data(
                        objectMapper.writeValueAsString(Map.of("type", "token", "content", result))));
            } else {
                llmClient.chatStream(ctx.apiKey(), ctx.model(), ctx.systemPrompt(), ctx.userPrompt(), token -> {
                    fullResponse.append(token);
                    try {
                        emitter.send(SseEmitter.event().data(
                                objectMapper.writeValueAsString(Map.of("type", "token", "content", token))));
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                });
            }
        } catch (Exception e) {
            log.warn("LLM streaming interrupted: {}", e.getMessage());
        }

        // 3. Save agent result, extract memories, emit done event
        try {
            AgentRole agentRole = ctx.agentRole();
            String text = fullResponse.toString();

            TaskAgentResultDto saved = txTemplate.execute(status -> {
                TaskAgentResult result = agentResultService.upsertText(taskId, agentRole, text);
                return agentResultService.toDto(result);
            });

            // Extract memories asynchronously (non-blocking)
            if (ctx.teamId() != null && text.length() > 100) {
                agentMemoryService.extractAndSaveAsync(ctx.teamId(), taskId, agentRole,
                        text, ctx.apiKey(), ctx.model());
            }

            Map<String, Object> doneEvent = new LinkedHashMap<>();
            doneEvent.put("type", "done");
            doneEvent.put("agentResult", saved);
            emitter.send(SseEmitter.event().data(objectMapper.writeValueAsString(doneEvent)));
            emitter.complete();
        } catch (Exception e) {
            log.error("Failed to save streaming agent result", e);
            sendSseError(emitter, "Fehler beim Speichern der Antwort");
        }
    }

    private StreamCtx buildStreamCtx(UUID taskId, String userMessage, List<UUID> documentIds, UUID userId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));

        if (task.getColumn() == com.actor.work.task.TaskColumn.FINISH) {
            throw new IllegalStateException("Keine KI-Aktion für abgeschlossene Tasks");
        }

        if (task.getSelectedAgent() == null) {
            agentRepository.findByRole(mapper.toAgentRole(task.getColumn()))
                    .ifPresent(task::setSelectedAgent);
        }
        if (task.getSelectedAgent() == null) {
            throw new IllegalStateException("No agent for column: " + task.getColumn());
        }

        Agent agent = task.getSelectedAgent();
        AgentRole agentRole = mapper.toAgentRole(task.getColumn());
        UUID teamId = task.getSprint() != null ? task.getSprint().getTeam().getId()
                : task.getBacklog() != null ? task.getBacklog().getTeam().getId()
                : null;

        String ragContext = teamId != null
                ? ragContextBuilder.retrieveContext(task.getDescription(), teamId, 5) : "";
        String memoryContext = teamId != null
                ? agentMemoryService.buildMemoryContext(teamId, agentRole) : "";
        String baseSystemPrompt = memoryContext.isBlank()
                ? agent.getSystemPrompt()
                : memoryContext + agent.getSystemPrompt();
        String systemPrompt = promptBuilder.buildSystemPrompt(baseSystemPrompt, ragContext);

        if (documentIds != null && !documentIds.isEmpty()) {
            String docCtx = buildDocumentContext(documentIds);
            if (!docCtx.isBlank()) systemPrompt = systemPrompt + "\n\nAngehängte Dokumente:\n" + docCtx;
        }

        String userPrompt = promptBuilder.buildAgentPrompt(task.getTitle(), task.getDescription(), userMessage);
        String apiKey = userService.getLlmApiKey(userId);
        String userModel = userService.getLlmModel(userId);
        String effectiveModel = (agent.getModel() != null && !agent.getModel().isBlank())
                ? agent.getModel() : userModel;

        List<McpConnection> connections = teamId != null
                ? mcpConnectionRepository.findByTeamIdAndIsActiveTrue(teamId)
                : List.of();

        return new StreamCtx(systemPrompt, userPrompt, apiKey, effectiveModel, agentRole, teamId, connections);
    }

    private void sendSseError(SseEmitter emitter, String message) {
        try {
            emitter.send(SseEmitter.event().data(
                    objectMapper.writeValueAsString(Map.of("type", "error", "message", message))));
        } catch (IOException e) {
            log.debug("Failed to send SSE error event");
        }
        emitter.complete();
    }

    @Transactional
    public TaskAgentResultDto processMessage(UUID taskId, String userMessage, List<UUID> documentIds, UUID userId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));

        if (task.getColumn() == com.actor.work.task.TaskColumn.FINISH) {
            throw new IllegalStateException("Keine KI-Aktion für abgeschlossene Tasks");
        }

        if (task.getSelectedAgent() == null) {
            agentRepository.findByRole(mapper.toAgentRole(task.getColumn()))
                    .ifPresent(task::setSelectedAgent);
        }

        if (task.getSelectedAgent() == null) {
            throw new IllegalStateException("No agent available for column: " + task.getColumn());
        }

        Agent agent = task.getSelectedAgent();
        AgentRole agentRole = mapper.toAgentRole(task.getColumn());
        UUID teamId = task.getSprint() != null ? task.getSprint().getTeam().getId()
                : task.getBacklog() != null ? task.getBacklog().getTeam().getId()
                : null;

        String ragContext = teamId != null
                ? ragContextBuilder.retrieveContext(task.getDescription(), teamId, 5)
                : "";
        String memoryCtx = teamId != null
                ? agentMemoryService.buildMemoryContext(teamId, agentRole) : "";
        String baseSystemPrompt = memoryCtx.isBlank()
                ? agent.getSystemPrompt() : memoryCtx + agent.getSystemPrompt();
        String systemPrompt = promptBuilder.buildSystemPrompt(baseSystemPrompt, ragContext);

        if (documentIds != null && !documentIds.isEmpty()) {
            String docContext = buildDocumentContext(documentIds);
            if (!docContext.isBlank()) {
                systemPrompt = systemPrompt + "\n\nAngehängte Dokumente:\n" + docContext;
            }
        }

        String userPrompt = promptBuilder.buildAgentPrompt(task.getTitle(), task.getDescription(), userMessage);

        String userApiKey = userService.getLlmApiKey(userId);
        String userModel = userService.getLlmModel(userId);
        String effectiveModel = (agent.getModel() != null && !agent.getModel().isBlank())
                ? agent.getModel() : userModel;

        List<McpConnection> connections = teamId != null
                ? mcpConnectionRepository.findByTeamIdAndIsActiveTrue(teamId)
                : List.of();
        List<McpToolDefinition> toolDefs = mcpToolExecutor.buildDefinitions(connections);

        String response = toolDefs.isEmpty()
                ? llmClient.chat(userApiKey, effectiveModel, systemPrompt, userPrompt)
                : llmClient.chatWithTools(userApiKey, effectiveModel, systemPrompt, userPrompt, toolDefs,
                        (name, inputJson) -> mcpToolExecutor.execute(name, inputJson, connections));

        TaskAgentResult result = agentResultService.upsertText(taskId, agentRole, response);
        return agentResultService.toDto(result);
    }

    private String buildDocumentContext(List<UUID> documentIds) {
        List<Document> docs = documentRepository.findAllByIdIn(documentIds);
        if (docs.isEmpty()) return "";

        StringBuilder sb = new StringBuilder();
        for (Document doc : docs) {
            String content = doc.getContent();
            if (content == null || content.isBlank()) continue;
            sb.append("### ").append(doc.getTitle()).append("\n");
            if (content.length() > MAX_DOC_CHARS) {
                sb.append(content, 0, MAX_DOC_CHARS).append("\n… [gekürzt]\n\n");
            } else {
                sb.append(content).append("\n\n");
            }
        }
        return sb.toString().trim();
    }
}
