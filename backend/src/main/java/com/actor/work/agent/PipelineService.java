package com.actor.work.agent;

import com.actor.integration.rag.RagContextBuilder;
import com.actor.llm.LlmClient;
import com.actor.llm.PromptBuilder;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.mapper.DtoMapper;
import com.actor.work.task.Task;
import com.actor.work.task.TaskColumn;
import com.actor.work.task.TaskRepository;
import com.actor.identity.user.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class PipelineService {

    private static final Logger log = LoggerFactory.getLogger(PipelineService.class);

    private static final List<TaskColumn> PIPELINE_COLUMNS = List.of(
            TaskColumn.REQUIREMENT_ENGINEER,
            TaskColumn.ANALYST,
            TaskColumn.ARCHITECT,
            TaskColumn.CODER,
            TaskColumn.TESTER,
            TaskColumn.AI_KNOWLEDGE_BASE,
            TaskColumn.DEVOPS
    );

    private final TaskRepository taskRepository;
    private final AgentRepository agentRepository;
    private final LlmClient llmClient;
    private final PromptBuilder promptBuilder;
    private final RagContextBuilder ragContextBuilder;
    private final UserService userService;
    private final DtoMapper mapper;
    private final TransactionTemplate txTemplate;
    private final ObjectMapper objectMapper;
    private final TaskAgentResultService agentResultService;

    private final ConcurrentHashMap<UUID, AtomicBoolean> cancellations = new ConcurrentHashMap<>();

    public PipelineService(TaskRepository taskRepository, AgentRepository agentRepository,
                           LlmClient llmClient, PromptBuilder promptBuilder,
                           RagContextBuilder ragContextBuilder, UserService userService,
                           DtoMapper mapper, PlatformTransactionManager txManager,
                           ObjectMapper objectMapper, TaskAgentResultService agentResultService) {
        this.taskRepository = taskRepository;
        this.agentRepository = agentRepository;
        this.llmClient = llmClient;
        this.promptBuilder = promptBuilder;
        this.ragContextBuilder = ragContextBuilder;
        this.userService = userService;
        this.mapper = mapper;
        this.txTemplate = new TransactionTemplate(txManager);
        this.objectMapper = objectMapper;
        this.agentResultService = agentResultService;
    }

    public void cancel(UUID taskId) {
        AtomicBoolean flag = cancellations.get(taskId);
        if (flag != null) flag.set(true);
    }

    @Async
    public void runPipeline(UUID taskId, TaskColumn startColumn, TaskColumn stopBefore,
                            UUID userId, SseEmitter emitter) {
        AtomicBoolean cancelled = new AtomicBoolean(false);
        cancellations.put(taskId, cancelled);
        emitter.onTimeout(emitter::complete);

        try {
            List<TaskColumn> columnsToRun = buildColumnRange(taskId, startColumn, stopBefore);
            send(emitter, Map.of("type", "pipeline-start", "totalColumns", columnsToRun.size(),
                    "columns", columnsToRun.stream().map(Enum::name).toList()));

            String apiKey = userService.getLlmApiKey(userId);
            String userModel = userService.getLlmModel(userId);

            String previousResult = "";

            for (TaskColumn column : columnsToRun) {
                if (cancelled.get()) {
                    send(emitter, Map.of("type", "pipeline-cancelled"));
                    emitter.complete();
                    return;
                }

                if (column == TaskColumn.CODER) {
                    Boolean designApproved = txTemplate.execute(status -> {
                        Task t = taskRepository.findById(taskId).orElse(null);
                        if (t == null) return false;
                        return t.isDesignApproved() || agentResultService.getForTaskAndRole(taskId, AgentRole.ARCHITECT) != null;
                    });
                    if (designApproved == null || !designApproved) {
                        log.warn("Pipeline: design approval missing before CODER stage for task {}", taskId);
                        send(emitter, Map.of("type", "stage-skipped", "column", column.name(),
                                "reason", "Design-Freigabe erforderlich: Vor der CODER-Stufe muss eine Architektur-/Design-Freigabe vorliegen."));
                        continue;
                    }
                }

                send(emitter, Map.of("type", "stage-start", "column", column.name()));

                StageCtx ctx;
                try {
                    final String prevRes = previousResult;
                    ctx = txTemplate.execute(status -> buildStageCtx(taskId, column, prevRes, apiKey, userModel));
                } catch (Exception e) {
                    log.warn("Pipeline: no agent for column {} on task {}: {}", column, taskId, e.getMessage());
                    send(emitter, Map.of("type", "stage-skipped", "column", column.name(),
                            "reason", e.getMessage() != null ? e.getMessage() : "Kein Agent konfiguriert"));
                    continue;
                }

                StringBuilder fullResponse = new StringBuilder();
                try {
                    final String colName = column.name();
                    llmClient.chatStream(ctx.apiKey(), ctx.model(), ctx.systemPrompt(), ctx.userPrompt(), token -> {
                        fullResponse.append(token);
                        try {
                            emitter.send(SseEmitter.event().data(
                                    objectMapper.writeValueAsString(Map.of(
                                            "type", "token", "column", colName, "content", token))));
                        } catch (IOException e) {
                            throw new UncheckedIOException(e);
                        }
                    });
                } catch (UncheckedIOException e) {
                    // Client disconnected
                    log.debug("Pipeline: client disconnected during column {}", column);
                    return;
                } catch (Exception e) {
                    if (cancelled.get()) {
                        send(emitter, Map.of("type", "pipeline-cancelled"));
                        emitter.complete();
                        return;
                    }
                    log.warn("Pipeline: LLM error for column {} on task {}: {}", column, taskId, e.getMessage());
                    send(emitter, Map.of("type", "pipeline-error", "column", column.name(),
                            "message", e.getMessage() != null ? e.getMessage() : "LLM-Fehler"));
                    emitter.complete();
                    return;
                }

                String resultText = fullResponse.toString();
                final AgentRole agentRole = ctx.agentRole();
                TaskAgentResultDto saved = txTemplate.execute(status -> {
                    TaskAgentResult result = agentResultService.upsertText(taskId, agentRole, resultText);
                    Task t = taskRepository.findById(taskId).orElseThrow();
                    t.setColumn(column);
                    if (column == TaskColumn.ARCHITECT) {
                        t.setDesignApproved(true);
                    }
                    taskRepository.save(t);
                    return agentResultService.toDto(result);
                });

                previousResult = resultText;
                send(emitter, Map.of("type", "stage-complete", "column", column.name(), "agentResult", saved));
            }

            // Advance to FINISH if we ran through all columns including DEVOPS
            if (stopBefore == null) {
                txTemplate.execute(status -> {
                    Task t = taskRepository.findById(taskId).orElseThrow();
                    t.setColumn(TaskColumn.FINISH);
                    taskRepository.save(t);
                    return null;
                });
            }

            send(emitter, Map.of("type", "pipeline-complete"));
            emitter.complete();

        } catch (Exception e) {
            log.error("Pipeline failed for task {}", taskId, e);
            send(emitter, Map.of("type", "pipeline-error", "message",
                    "Pipeline fehlgeschlagen: " + (e.getMessage() != null ? e.getMessage() : "Unbekannter Fehler")));
            emitter.complete();
        } finally {
            cancellations.remove(taskId);
        }
    }

    private List<TaskColumn> buildColumnRange(UUID taskId, TaskColumn startColumn, TaskColumn stopBefore) {
        TaskColumn effectiveStart = startColumn;
        if (effectiveStart == null) {
            effectiveStart = txTemplate.execute(status ->
                    taskRepository.findById(taskId)
                            .map(Task::getColumn)
                            .orElse(PIPELINE_COLUMNS.get(0)));
        }
        if (effectiveStart == TaskColumn.FINISH) {
            effectiveStart = PIPELINE_COLUMNS.get(0);
        }

        int startIdx = Math.max(0, PIPELINE_COLUMNS.indexOf(effectiveStart));
        int endIdx = stopBefore != null
                ? Math.max(startIdx, PIPELINE_COLUMNS.indexOf(stopBefore))
                : PIPELINE_COLUMNS.size();
        if (endIdx < 0) endIdx = PIPELINE_COLUMNS.size();

        return new ArrayList<>(PIPELINE_COLUMNS.subList(startIdx, endIdx));
    }

    private record StageCtx(String systemPrompt, String userPrompt, String apiKey, String model, AgentRole agentRole) {}

    private StageCtx buildStageCtx(UUID taskId, TaskColumn column, String previousResult,
                                    String apiKey, String userModel) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));

        AgentRole agentRole = mapper.toAgentRole(column);

        Agent agent = agentRepository.findByRole(agentRole)
                .orElseThrow(() -> new IllegalStateException("Kein Agent für Spalte " + column));

        UUID teamId = task.getSprint() != null ? task.getSprint().getTeam().getId()
                : task.getBacklog() != null ? task.getBacklog().getTeam().getId() : null;

        String ragContext = teamId != null
                ? ragContextBuilder.retrieveContext(task.getDescription(), teamId, 5) : "";

        String systemPrompt = promptBuilder.buildSystemPrompt(agent.getSystemPrompt(), ragContext);
        if (!previousResult.isBlank()) {
            int cap = Math.min(previousResult.length(), 3000);
            systemPrompt += "\n\nVorgänger-Ergebnis (Kontext):\n" + previousResult.substring(0, cap);
        }

        String userPrompt = promptBuilder.buildAgentPrompt(task.getTitle(), task.getDescription(), null);
        String effectiveModel = (agent.getModel() != null && !agent.getModel().isBlank())
                ? agent.getModel() : userModel;

        return new StageCtx(systemPrompt, userPrompt, apiKey, effectiveModel, agentRole);
    }

    private void send(SseEmitter emitter, Object data) {
        try {
            emitter.send(SseEmitter.event().data(objectMapper.writeValueAsString(data)));
        } catch (IOException e) {
            log.debug("Pipeline SSE send failed: {}", e.getMessage());
        }
    }
}
