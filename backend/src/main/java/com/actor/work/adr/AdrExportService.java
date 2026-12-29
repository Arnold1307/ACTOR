package com.actor.work.adr;

import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.work.agent.AgentRole;
import com.actor.work.agent.TaskAgentResult;
import com.actor.work.agent.TaskAgentResultRepository;
import com.actor.work.task.Task;
import com.actor.work.task.TaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@Service
public class AdrExportService {

    private static final Logger log = LoggerFactory.getLogger(AdrExportService.class);
    public static final Path DEFAULT_ADR_DIR = Path.of("docs/adrs");

    private static final Pattern ADR_FILE_PATTERN = Pattern.compile("^ADR-(\\d{3,})\\.md$", Pattern.CASE_INSENSITIVE);

    private final TaskRepository taskRepository;
    private final TaskAgentResultRepository agentResultRepository;

    public AdrExportService(TaskRepository taskRepository, TaskAgentResultRepository agentResultRepository) {
        this.taskRepository = taskRepository;
        this.agentResultRepository = agentResultRepository;
    }

    /**
     * Export architectural decision for a specific task to docs/adrs/ADR-xxx.md
     */
    public Path exportAdrForTask(UUID taskId) {
        return exportAdrForTask(taskId, DEFAULT_ADR_DIR);
    }

    public Path exportAdrForTask(UUID taskId, Path outputDirectory) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + taskId));

        TaskAgentResult architectResult = agentResultRepository.findByTaskIdAndAgentRole(taskId, AgentRole.ARCHITECT)
                .orElseThrow(() -> new IllegalStateException("Keine Architekturentscheidung (AgentRole.ARCHITECT) für Task " + taskId + " vorhanden."));

        String rawContent = architectResult.getTextContent();
        if (rawContent == null || rawContent.isBlank()) {
            throw new IllegalStateException("Architekturentscheidung für Task " + taskId + " enthält keinen Inhalt.");
        }

        int nextIndex = determineNextAdrIndex(outputDirectory);
        String adrMarkdown = buildAdrMarkdown(nextIndex, task, rawContent);

        return writeAdrFile(outputDirectory, nextIndex, adrMarkdown);
    }

    /**
     * Export an explicit architectural decision record to file.
     */
    public Path exportAdr(String title, String context, String decision, String consequences,
                          String status, UUID taskId, Path outputDirectory) {
        int nextIndex = determineNextAdrIndex(outputDirectory);
        String taskRef = null;
        if (taskId != null) {
            taskRef = taskRepository.findById(taskId)
                    .map(t -> t.getTitle() + " (" + t.getId() + ")")
                    .orElse(taskId.toString());
        }

        String markdown = formatAdr(
                nextIndex,
                title != null ? title : "Architekturentscheidung",
                status != null ? status : "Angenommen",
                LocalDate.now(),
                taskRef != null ? taskRef : "Keine Task-Referenz",
                context != null ? context : "Kontext und Problemstellung wurden nicht separat spezifiziert.",
                decision != null ? decision : "Entscheidung wurde getroffen.",
                consequences != null ? consequences : "Keine direkten Konsequenzen dokumentiert."
        );

        return writeAdrFile(outputDirectory, nextIndex, markdown);
    }

    /**
     * Export all architectural decisions across all tasks to markdown ADRs.
     */
    public List<Path> exportAllAdrs(Path outputDirectory) {
        List<TaskAgentResult> results = agentResultRepository.findAllByAgentRole(AgentRole.ARCHITECT);
        List<Path> written = new ArrayList<>();
        for (TaskAgentResult result : results) {
            if (result.getTask() != null && result.getTextContent() != null && !result.getTextContent().isBlank()) {
                try {
                    Path p = exportAdrForTask(result.getTask().getId(), outputDirectory);
                    written.add(p);
                } catch (Exception e) {
                    log.warn("Could not export ADR for task {}: {}", result.getTask().getId(), e.getMessage());
                }
            }
        }
        return written;
    }

    public String formatAdr(int index, String title, String status, LocalDate date,
                            String taskRef, String context, String decision, String consequences) {
        String paddedIndex = String.format("%03d", index);
        String formattedDate = date != null ? date.format(DateTimeFormatter.ISO_LOCAL_DATE) : LocalDate.now().toString();

        return """
                # [ADR-%s] %s

                - **Status:** %s
                - **Datum:** %s
                - **Entscheider:** ARCHITECT-Agent (ACTOR)
                - **Task-Referenz:** %s

                ## Kontext und Problemstellung
                %s

                ## Entscheidung
                %s

                ## Konsequenzen
                %s
                """.formatted(paddedIndex, title, status, formattedDate, taskRef, context, decision, consequences);
    }

    private String buildAdrMarkdown(int index, Task task, String rawContent) {
        String title = task.getTitle();
        if (title.startsWith("[") && title.contains("]")) {
            title = title.substring(title.indexOf(']') + 1).trim();
        }

        String context = extractSection(rawContent, "kontext", "problemstellung", "hintergrund", "context");
        String decision = extractSection(rawContent, "entscheidung", "beschluss", "decision", "architektur");
        String consequences = extractSection(rawContent, "konsequenzen", "folgen", "consequences", "auswirkungen");

        if (context.isBlank()) {
            context = task.getDescription() != null && !task.getDescription().isBlank()
                    ? task.getDescription()
                    : "Architekturentwurf für Work Item: " + task.getTitle();
        }
        if (decision.isBlank()) {
            decision = rawContent.trim();
        }
        if (consequences.isBlank()) {
            consequences = "Positive Auswirkungen auf Systemstruktur, Wartbarkeit und Traceability.";
        }

        String taskRef = task.getTitle() + " (ID: " + task.getId() + ")";
        return formatAdr(index, title, "Angenommen", LocalDate.now(), taskRef, context, decision, consequences);
    }

    private String extractSection(String content, String... sectionKeywords) {
        for (String kw : sectionKeywords) {
            Pattern p = Pattern.compile("(?i)(?:^|\\n)#{1,3}\\s*.*?" + Pattern.quote(kw) + ".*?\\n(.*?)(?=\\n#{1,3}\\s|\\z)", Pattern.DOTALL);
            Matcher m = p.matcher(content);
            if (m.find()) {
                return m.group(1).trim();
            }
        }
        return "";
    }

    public synchronized int determineNextAdrIndex(Path directory) {
        if (!Files.exists(directory)) {
            return 1;
        }
        int maxIndex = 0;
        try (Stream<Path> stream = Files.list(directory)) {
            for (Path file : stream.toList()) {
                Matcher matcher = ADR_FILE_PATTERN.matcher(file.getFileName().toString());
                if (matcher.matches()) {
                    try {
                        int num = Integer.parseInt(matcher.group(1));
                        if (num > maxIndex) {
                            maxIndex = num;
                        }
                    } catch (NumberFormatException ignored) {}
                }
            }
        } catch (IOException e) {
            log.warn("Failed to list ADR directory {}: {}", directory, e.getMessage());
        }
        return maxIndex + 1;
    }

    private Path writeAdrFile(Path directory, int index, String content) {
        try {
            Files.createDirectories(directory);
            String filename = String.format("ADR-%03d.md", index);
            Path filePath = directory.resolve(filename);
            Files.writeString(filePath, content);
            log.info("ADR erfolgreich exportiert nach: {}", filePath.toAbsolutePath());
            return filePath;
        } catch (IOException e) {
            throw new UncheckedIOException("Fehler beim Schreiben der ADR-Datei in " + directory, e);
        }
    }
}
