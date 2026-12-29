package com.actor.work.agent;

import com.actor.collaboration.document.Document;
import com.actor.collaboration.document.DocumentRepository;
import com.actor.identity.user.User;
import com.actor.identity.user.UserRepository;
import com.actor.identity.user.UserService;
import com.actor.integration.rag.RagContextBuilder;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import com.actor.work.task.Task;
import com.actor.work.task.TaskRepository;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AgentChatService {

    private static final Logger log = LoggerFactory.getLogger(AgentChatService.class);
    private static final int MAX_DOC_CHARS = 3000;

    private static final String SYSTEM_PROMPT =
            "Du bist ein hilfreicher Software-Entwicklungsassistent für das ACTOR-Team. " +
            "Beantworte Fragen zu Tasks, Code, Dokumentation und Problemen des Teams. " +
            "Sei präzise, konstruktiv und praxisorientiert. " +
            "Antworte immer auf Deutsch.";

    private final AgentChatMessageRepository chatRepository;
    private final AgentNotificationRepository notificationRepository;
    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final DocumentRepository documentRepository;
    private final RagContextBuilder ragContextBuilder;
    private final UserService userService;
    private final com.actor.llm.LlmClient llmClient;
    private final TransactionTemplate txTemplate;
    private final ObjectMapper objectMapper;

    public AgentChatService(AgentChatMessageRepository chatRepository,
                            AgentNotificationRepository notificationRepository,
                            TeamRepository teamRepository,
                            UserRepository userRepository,
                            TaskRepository taskRepository,
                            DocumentRepository documentRepository,
                            RagContextBuilder ragContextBuilder,
                            UserService userService,
                            com.actor.llm.LlmClient llmClient,
                            PlatformTransactionManager txManager,
                            ObjectMapper objectMapper) {
        this.chatRepository = chatRepository;
        this.notificationRepository = notificationRepository;
        this.teamRepository = teamRepository;
        this.userRepository = userRepository;
        this.taskRepository = taskRepository;
        this.documentRepository = documentRepository;
        this.ragContextBuilder = ragContextBuilder;
        this.userService = userService;
        this.llmClient = llmClient;
        this.txTemplate = new TransactionTemplate(txManager);
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<AgentChatEntryDto> getHistory(UUID teamId, UUID userId) {
        List<AgentChatEntryDto> entries = new ArrayList<>();

        chatRepository.findByTeamIdAndUserIdOrderByCreatedAtAsc(teamId, userId)
                .forEach(msg -> entries.add(new AgentChatEntryDto(
                        msg.getId(),
                        msg.getContent(),
                        msg.isFromAgent(),
                        "CHAT",
                        null,
                        msg.getReferencedTaskId(),
                        null,
                        true,
                        msg.getCreatedAt()
                )));

        notificationRepository.findByTargetUserIdAndTeamIdOrderByCreatedAtAsc(userId, teamId)
                .forEach(n -> entries.add(new AgentChatEntryDto(
                        n.getId(),
                        n.getMessage(),
                        true,
                        "NOTIFICATION",
                        n.getAgentRole().name(),
                        n.getTask().getId(),
                        n.getTask().getTitle(),
                        n.isRead(),
                        n.getCreatedAt()
                )));

        entries.sort(Comparator.comparing(AgentChatEntryDto::createdAt));
        return entries;
    }

    @Async
    public void sendMessageStream(UUID teamId, UUID userId, AgentChatRequest request, SseEmitter emitter) {
        emitter.onTimeout(emitter::complete);

        record ChatCtx(String systemPrompt, String userPrompt, String apiKey, String model,
                       UUID referencedTaskId, UUID savedUserMsgId) {}

        ChatCtx ctx;
        try {
            ctx = txTemplate.execute(status -> {
                Team team = teamRepository.findById(teamId).orElseThrow();
                User user = userRepository.findById(userId).orElseThrow();

                StringBuilder systemBuilder = new StringBuilder(SYSTEM_PROMPT);

                // RAG context
                String ragContext = ragContextBuilder.retrieveContext(request.content(), teamId, 3);
                if (ragContext != null && !ragContext.isBlank()) {
                    systemBuilder.append("\n\nRelevanter Kontext:\n").append(ragContext);
                }

                // Referenced task context
                UUID taskId = request.taskId();
                if (taskId != null) {
                    taskRepository.findById(taskId).ifPresent(task -> {
                        systemBuilder.append("\n\nReferenzierter Task: ").append(task.getTitle())
                                .append("\nBeschreibung: ").append(task.getDescription());
                    });
                }

                // Document context
                if (request.documentIds() != null && !request.documentIds().isEmpty()) {
                    String docCtx = buildDocumentContext(request.documentIds());
                    if (!docCtx.isBlank()) {
                        systemBuilder.append("\n\nAngehängte Dokumente:\n").append(docCtx);
                    }
                }

                // Save user message
                AgentChatMessage userMsg = new AgentChatMessage();
                userMsg.setTeam(team);
                userMsg.setUser(user);
                userMsg.setContent(request.content());
                userMsg.setFromAgent(false);
                userMsg.setReferencedTaskId(taskId);
                AgentChatMessage saved = chatRepository.save(userMsg);

                String apiKey = userService.getLlmApiKey(userId);
                String model = userService.getLlmModel(userId);

                return new ChatCtx(systemBuilder.toString(), request.content(), apiKey, model, taskId, saved.getId());
            });
        } catch (Exception e) {
            log.error("Failed to prepare agent chat context", e);
            sendSseError(emitter, "Chat-Kontext konnte nicht geladen werden");
            return;
        }

        // Stream LLM tokens
        StringBuilder fullResponse = new StringBuilder();
        try {
            llmClient.chatStream(ctx.apiKey(), ctx.model(), ctx.systemPrompt(), ctx.userPrompt(), token -> {
                fullResponse.append(token);
                try {
                    emitter.send(SseEmitter.event().data(
                            objectMapper.writeValueAsString(Map.of("type", "token", "content", token))));
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
        } catch (Exception e) {
            log.warn("Agent chat LLM streaming interrupted: {}", e.getMessage());
        }

        // Save agent response, emit done event
        try {
            String responseText = fullResponse.toString();
            AgentChatEntryDto agentEntry = txTemplate.execute(status -> {
                Team team = teamRepository.findById(teamId).orElseThrow();
                User user = userRepository.findById(userId).orElseThrow();

                AgentChatMessage agentMsg = new AgentChatMessage();
                agentMsg.setTeam(team);
                agentMsg.setUser(user);
                agentMsg.setContent(responseText);
                agentMsg.setFromAgent(true);
                agentMsg.setReferencedTaskId(ctx.referencedTaskId());
                AgentChatMessage saved = chatRepository.save(agentMsg);

                return new AgentChatEntryDto(
                        saved.getId(), responseText, true, "CHAT",
                        null, ctx.referencedTaskId(), null, true, saved.getCreatedAt());
            });

            emitter.send(SseEmitter.event().data(
                    objectMapper.writeValueAsString(Map.of("type", "done", "entry", agentEntry))));
            emitter.complete();
        } catch (Exception e) {
            log.error("Failed to save agent chat response", e);
            sendSseError(emitter, "Fehler beim Speichern der Antwort");
        }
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
