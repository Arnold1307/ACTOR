package com.actor.work.agent;

import com.actor.llm.LlmClient;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import com.actor.work.task.Task;
import com.actor.work.task.TaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class AgentMemoryService {

    private static final Logger log = LoggerFactory.getLogger(AgentMemoryService.class);
    private static final int MAX_INJECTED_MEMORIES = 5;
    private static final int MAX_MEMORY_CHARS = 4000;

    private static final String EXTRACTION_SYSTEM = """
            You extract key decisions and learnings from AI agent responses into concise, reusable memory summaries.
            Respond with a single JSON array of strings — each string is one memory item (max 200 chars each).
            Extract only genuinely reusable insights, architectural decisions, or important constraints.
            If there is nothing worth remembering, respond with an empty array: []
            Example: ["Chose PostgreSQL over MySQL for JSONB support", "API uses snake_case for all fields"]
            """;

    private final AgentMemoryRepository memoryRepository;
    private final TeamRepository teamRepository;
    private final TaskRepository taskRepository;
    private final LlmClient llmClient;

    public AgentMemoryService(AgentMemoryRepository memoryRepository, TeamRepository teamRepository,
                               TaskRepository taskRepository, LlmClient llmClient) {
        this.memoryRepository = memoryRepository;
        this.teamRepository = teamRepository;
        this.taskRepository = taskRepository;
        this.llmClient = llmClient;
    }

    @Transactional(readOnly = true)
    public List<AgentMemoryDto> getMemories(UUID teamId, AgentRole agentRole) {
        List<AgentMemory> memories = agentRole != null
                ? memoryRepository.findByTeamIdAndAgentRoleOrderByPinnedDescCreatedAtDesc(teamId, agentRole)
                : memoryRepository.findByTeamIdOrderByCreatedAtDesc(teamId);
        return memories.stream().map(this::toDto).toList();
    }

    @Transactional
    public AgentMemoryDto saveMemory(UUID teamId, SaveMemoryRequest req) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
        AgentMemory memory = new AgentMemory();
        memory.setTeam(team);
        memory.setAgentRole(req.agentRole());
        memory.setSummary(req.summary());
        if (req.sourceTaskId() != null) {
            taskRepository.findById(req.sourceTaskId()).ifPresent(memory::setSourceTask);
        }
        return toDto(memoryRepository.save(memory));
    }

    @Transactional
    public AgentMemoryDto togglePin(UUID memoryId) {
        AgentMemory memory = memoryRepository.findById(memoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Memory not found"));
        memory.setPinned(!memory.isPinned());
        return toDto(memoryRepository.save(memory));
    }

    @Transactional
    public void deleteMemory(UUID memoryId) {
        if (!memoryRepository.existsById(memoryId)) {
            throw new ResourceNotFoundException("Memory not found");
        }
        memoryRepository.deleteById(memoryId);
    }

    /** Builds a memory context block to prepend to the agent system prompt. */
    @Transactional(readOnly = true)
    public String buildMemoryContext(UUID teamId, AgentRole agentRole) {
        List<AgentMemory> memories = memoryRepository
                .findByTeamIdAndAgentRoleOrderByPinnedDescCreatedAtDesc(
                        teamId, agentRole, PageRequest.of(0, MAX_INJECTED_MEMORIES));
        if (memories.isEmpty()) return "";

        StringBuilder sb = new StringBuilder("## Team Memory (important decisions & learnings)\n");
        for (AgentMemory m : memories) {
            sb.append("- ").append(m.getSummary()).append("\n");
        }
        sb.append("\n");
        if (sb.length() > MAX_MEMORY_CHARS) {
            return sb.substring(0, MAX_MEMORY_CHARS) + "\n...[weitere Memories gekürzt]\n\n";
        }
        return sb.toString();
    }

    @Async
    public void extractAndSaveAsync(UUID teamId, UUID taskId, AgentRole agentRole,
                                    String responseText, String apiKey, String model) {
        try {
            if (responseText == null || responseText.isBlank() || responseText.length() < 100) return;
            String truncated = responseText.length() > 3000 ? responseText.substring(0, 3000) : responseText;
            String userPrompt = "Agent role: " + agentRole.name() + "\n\nAgent response:\n" + truncated;
            String raw = llmClient.chat(apiKey, model, EXTRACTION_SYSTEM, userPrompt);
            if (raw == null || raw.isBlank()) return;

            // Parse JSON array
            String json = raw.trim();
            if (json.startsWith("```")) {
                json = json.replaceAll("```[a-z]*\n?", "").trim();
            }
            if (!json.startsWith("[")) return;
            json = json.replaceAll("[\\[\\]\"]", "");
            String[] items = json.split(",");

            Team team = teamRepository.findById(teamId).orElse(null);
            if (team == null) return;
            Task sourceTask = taskId != null ? taskRepository.findById(taskId).orElse(null) : null;

            for (String item : items) {
                String summary = item.trim();
                if (summary.isBlank() || summary.length() < 10) continue;
                AgentMemory memory = new AgentMemory();
                memory.setTeam(team);
                memory.setAgentRole(agentRole);
                memory.setSummary(summary.length() > 200 ? summary.substring(0, 200) : summary);
                memory.setSourceTask(sourceTask);
                memoryRepository.save(memory);
            }
        } catch (Exception e) {
            log.debug("Memory extraction skipped: {}", e.getMessage());
        }
    }

    private AgentMemoryDto toDto(AgentMemory m) {
        return new AgentMemoryDto(
                m.getId(),
                m.getTeam().getId(),
                m.getAgentRole(),
                m.getSummary(),
                m.getSourceTask() != null ? m.getSourceTask().getId() : null,
                m.getSourceTask() != null ? m.getSourceTask().getTitle() : null,
                m.isPinned(),
                m.getCreatedAt()
        );
    }
}
