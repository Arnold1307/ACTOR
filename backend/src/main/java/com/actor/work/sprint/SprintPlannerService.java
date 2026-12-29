package com.actor.work.sprint;

import com.actor.identity.user.UserService;
import com.actor.llm.LlmClient;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.work.backlog.Backlog;
import com.actor.work.backlog.BacklogRepository;
import com.actor.work.task.Task;
import com.actor.work.task.TaskRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class SprintPlannerService {

    private static final Logger log = LoggerFactory.getLogger(SprintPlannerService.class);

    private static final String SYSTEM_PROMPT = """
            You are the Sprint Planner AI in ACTOR. Analyze the backlog and recommend which tasks to include
            in the next sprint. Respond ONLY with valid JSON — no markdown fences, no preamble.
            Format: {"recommendation":"...","selectedTaskIds":["uuid"],"totalEstimatedPoints":0,"warnings":[]}
            """;

    private final BacklogRepository backlogRepository;
    private final TaskRepository taskRepository;
    private final LlmClient llmClient;
    private final UserService userService;
    private final ObjectMapper objectMapper;

    public SprintPlannerService(BacklogRepository backlogRepository, TaskRepository taskRepository,
                                 LlmClient llmClient, UserService userService, ObjectMapper objectMapper) {
        this.backlogRepository = backlogRepository;
        this.taskRepository = taskRepository;
        this.llmClient = llmClient;
        this.userService = userService;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public SprintPlanSuggestionDto suggest(UUID teamId, SprintPlannerRequest req, UUID userId) {
        Backlog backlog = backlogRepository.findByTeamId(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Backlog not found"));
        List<Task> tasks = taskRepository.findByBacklogId(backlog.getId());

        if (tasks.isEmpty()) {
            return new SprintPlanSuggestionDto(
                    "Der Backlog ist leer. Erstelle zunächst Tasks.",
                    List.of(), 0, List.of());
        }

        String apiKey = userService.getLlmApiKey(userId);
        String model = userService.getLlmModel(userId);
        String userPrompt = buildPrompt(req.goal(), req.capacityPoints(), tasks);

        try {
            String raw = llmClient.chat(apiKey, model, SYSTEM_PROMPT, userPrompt);
            return parseResponse(raw, tasks);
        } catch (Exception e) {
            log.error("Sprint planner LLM call failed", e);
            throw new RuntimeException("KI-Fehler beim Sprint Planning: " + e.getMessage());
        }
    }

    private String buildPrompt(String goal, int capacity, List<Task> tasks) {
        StringBuilder sb = new StringBuilder();
        sb.append("Sprint Goal: ").append(goal).append("\n");
        sb.append("Team Capacity: ").append(capacity).append(" story points\n\n");
        sb.append("Backlog Tasks:\n");
        for (Task t : tasks) {
            sb.append("- ID: ").append(t.getId())
              .append(", Title: ").append(t.getTitle())
              .append(", Priority: ").append(t.getPriority())
              .append(", SP: ").append(t.getVelocity() != null ? t.getVelocity() : "?")
              .append("\n");
            if (t.getDescription() != null && !t.getDescription().isBlank()) {
                String desc = t.getDescription().length() > 150
                        ? t.getDescription().substring(0, 150) + "..." : t.getDescription();
                sb.append("  Description: ").append(desc).append("\n");
            }
        }
        return sb.toString();
    }

    private SprintPlanSuggestionDto parseResponse(String raw, List<Task> tasks) {
        try {
            String json = raw.trim();
            if (json.startsWith("```")) {
                json = json.replaceAll("```[a-z]*\n?", "").trim();
            }
            JsonNode node = objectMapper.readTree(json);

            String recommendation = node.path("recommendation").asText("Keine Empfehlung");
            int totalPoints = node.path("totalEstimatedPoints").asInt(0);

            List<UUID> selectedIds = new ArrayList<>();
            JsonNode idsNode = node.path("selectedTaskIds");
            if (idsNode.isArray()) {
                for (JsonNode id : idsNode) {
                    try { selectedIds.add(UUID.fromString(id.asText())); }
                    catch (IllegalArgumentException ignored) {}
                }
            }

            List<String> warnings = new ArrayList<>();
            JsonNode warnNode = node.path("warnings");
            if (warnNode.isArray()) {
                for (JsonNode w : warnNode) warnings.add(w.asText());
            }

            // Validate: only return IDs that actually exist in backlog
            List<UUID> validTaskIds = tasks.stream().map(Task::getId).toList();
            selectedIds.retainAll(validTaskIds);

            return new SprintPlanSuggestionDto(recommendation, selectedIds, totalPoints, warnings);
        } catch (Exception e) {
            log.warn("Failed to parse sprint planner response: {}", e.getMessage());
            return new SprintPlanSuggestionDto(raw, List.of(), 0,
                    List.of("Antwort konnte nicht geparst werden"));
        }
    }
}
