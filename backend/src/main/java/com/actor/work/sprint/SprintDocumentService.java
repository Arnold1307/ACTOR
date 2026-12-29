package com.actor.work.sprint;

import com.actor.collaboration.document.DocumentDto;
import com.actor.collaboration.document.DocumentService;
import com.actor.work.task.Task;
import com.actor.work.task.TaskColumn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class SprintDocumentService {

    private static final DateTimeFormatter DE_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final DocumentService documentService;
    private final JdbcTemplate jdbcTemplate;

    public SprintDocumentService(DocumentService documentService, JdbcTemplate jdbcTemplate) {
        this.documentService = documentService;
        this.jdbcTemplate = jdbcTemplate;
    }

    public DocumentDto generateRetroDocument(Sprint sprint) {
        String title = "Sprint Retrospektive: " + sprint.getName();
        String content = buildRetroMarkdown(sprint);
        return documentService.createRetroText(sprint.getTeam().getId(), title, content);
    }

    /** Legacy overload used by manual completion (kept for compatibility). */
    public DocumentDto generateRetroDocument(Sprint sprint, UUID creatorId) {
        return generateRetroDocument(sprint);
    }

    private String buildRetroMarkdown(Sprint sprint) {
        List<Task> tasks = sprint.getTasks();

        long finished   = tasks.stream().filter(t -> t.getColumn() == TaskColumn.FINISH).count();
        long inProgress = tasks.stream().filter(t ->
                t.getColumn() != TaskColumn.FINISH &&
                t.getColumn() != TaskColumn.REQUIREMENT_ENGINEER).count();
        long notStarted = tasks.stream().filter(t -> t.getColumn() == TaskColumn.REQUIREMENT_ENGINEER).count();
        long totalSP    = tasks.stream().mapToLong(t -> t.getVelocity() != null ? t.getVelocity() : 0).sum();
        long doneSP     = tasks.stream()
                .filter(t -> t.getColumn() == TaskColumn.FINISH)
                .mapToLong(t -> t.getVelocity() != null ? t.getVelocity() : 0).sum();

        StringBuilder sb = new StringBuilder();

        // ── Header ──────────────────────────────────────────────────────────
        sb.append("# Sprint Retrospektive: ").append(sprint.getName()).append("\n\n");
        sb.append("**Zeitraum:** ").append(fmt(sprint.getStartDate()))
          .append(" – ").append(fmt(sprint.getEndDate())).append("\n");
        if (sprint.getGoal() != null && !sprint.getGoal().isBlank()) {
            sb.append("**Ziel:** ").append(sprint.getGoal()).append("\n");
        }
        sb.append("**Abgeschlossen am:** ").append(fmt(LocalDate.now())).append("\n\n");
        sb.append("---\n\n");

        // ── Kennzahlen ──────────────────────────────────────────────────────
        sb.append("## Kennzahlen\n\n");
        sb.append("| Kennzahl | Wert |\n|---|---|\n");
        sb.append("| Tasks gesamt | ").append(tasks.size()).append(" |\n");
        sb.append("| Abgeschlossen (FINISH) | ").append(finished).append(" |\n");
        sb.append("| Noch in Bearbeitung | ").append(inProgress).append(" |\n");
        sb.append("| Nicht begonnen | ").append(notStarted).append(" |\n");
        sb.append("| Story Points gesamt | ").append(totalSP).append(" |\n");
        sb.append("| Story Points abgeschlossen | ").append(doneSP).append(" |\n\n");
        sb.append("---\n\n");

        // ── Was lief gut ────────────────────────────────────────────────────
        sb.append("## Was lief gut?\n\n");
        sb.append("> *Was haben wir gut gemacht? Was hat uns geholfen? Was sollen wir beibehalten?*\n\n");
        sb.append("- \n\n");
        sb.append("---\n\n");

        // ── Was lief schlecht ───────────────────────────────────────────────
        sb.append("## Was lief schlecht?\n\n");
        sb.append("> *Was hat uns gebremst oder frustriert? Welche Hindernisse gab es?*\n\n");
        sb.append("- \n\n");
        sb.append("---\n\n");

        // ── Verbesserungen ──────────────────────────────────────────────────
        sb.append("## Was können wir verbessern?\n\n");
        sb.append("> *Konkrete Vorschläge für den nächsten Sprint*\n\n");
        sb.append("- \n\n");
        sb.append("---\n\n");

        // ── Start · Stop · Continue ─────────────────────────────────────────
        sb.append("## Start · Stop · Continue\n\n");
        sb.append("| Start (neu anfangen) | Stop (aufhören) | Continue (beibehalten) |\n");
        sb.append("|---|---|---|\n");
        sb.append("| | | |\n\n");
        sb.append("---\n\n");

        // ── Action Points ───────────────────────────────────────────────────
        sb.append("## Action Points\n\n");
        sb.append("| # | Maßnahme | Verantwortlich | Bis wann |\n");
        sb.append("|---|---|---|---|\n");
        sb.append("| 1 | | | |\n");
        sb.append("| 2 | | | |\n");
        sb.append("| 3 | | | |\n\n");
        sb.append("---\n\n");

        // ── Team-Stimmung ───────────────────────────────────────────────────
        sb.append("## Team-Stimmung\n\n");
        sb.append("> *Wie hat sich das Team während des Sprints gefühlt? (1 = sehr schlecht, 10 = ausgezeichnet)*\n\n");
        sb.append("| Mitglied | Bewertung | Kommentar |\n");
        sb.append("|---|---|---|\n");
        List<Map<String, Object>> members = jdbcTemplate.queryForList(
                "SELECT u.username FROM users u " +
                "JOIN user_team_membership m ON u.id = m.user_id WHERE m.team_id = ? AND u.role != 'ADMIN'",
                sprint.getTeam().getId());
        for (Map<String, Object> m : members) {
            sb.append("| ").append(m.get("username")).append(" | | |\n");
        }
        sb.append("\n---\n\n");

        // ── Tasks nach Bereich ──────────────────────────────────────────────
        sb.append("## Tasks nach finalem Bereich\n\n");
        Map<TaskColumn, List<Task>> byColumn = tasks.stream()
                .collect(Collectors.groupingBy(Task::getColumn));
        for (TaskColumn col : TaskColumn.values()) {
            List<Task> colTasks = byColumn.getOrDefault(col, List.of());
            if (!colTasks.isEmpty()) {
                sb.append("### ").append(col.name()).append("\n");
                for (Task t : colTasks) {
                    String assignee = t.getAssignee() != null ? t.getAssignee().getUsername() : "—";
                    long sp = t.getVelocity() != null ? t.getVelocity() : 0;
                    sb.append("- **").append(t.getTitle()).append("** (")
                      .append(t.getPriority()).append(", ").append(sp).append(" SP) — ").append(assignee).append("\n");
                }
                sb.append("\n");
            }
        }
        sb.append("---\n\n");

        // ── Team ────────────────────────────────────────────────────────────
        sb.append("## Team\n\n");
        sb.append("| Mitglied | Team-Rolle |\n|---|---|\n");
        List<Map<String, Object>> teamMembers = jdbcTemplate.queryForList(
                "SELECT u.username, m.team_role FROM users u " +
                "JOIN user_team_membership m ON u.id = m.user_id WHERE m.team_id = ? AND u.role != 'ADMIN'",
                sprint.getTeam().getId());
        for (Map<String, Object> m : teamMembers) {
            sb.append("| ").append(m.get("username"))
              .append(" | ").append(labelTeamRole((String) m.get("team_role")))
              .append(" |\n");
        }

        return sb.toString();
    }

    private String fmt(LocalDate d) {
        return d != null ? d.format(DE_DATE) : "—";
    }

    private String labelTeamRole(String role) {
        if (role == null) return "Mitglied";
        return switch (role) {
            case "SCRUM_MASTER"     -> "Scrum Master";
            case "PRODUCT_OWNER"    -> "Product Owner";
            case "DEVELOPER"        -> "Developer";
            case "BUSINESS_ANALYST" -> "Business Analyst";
            case "TEAM_ADMIN"       -> "Team Admin";
            default                 -> "Mitglied";
        };
    }
}
