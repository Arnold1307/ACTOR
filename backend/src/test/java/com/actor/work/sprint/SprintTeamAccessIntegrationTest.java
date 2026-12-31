package com.actor.work.sprint;

import com.actor.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Sprints und Aufgaben eines Teams sind für andere Teams weder lesbar noch änderbar. */
@SuppressWarnings({"unchecked", "rawtypes"})
@Tag("docker")
class SprintTeamAccessIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    JdbcTemplate jdbc;

    String ownerToken;
    String ownerTeam;
    String ownerSprint;
    String ownerTask;
    String otherToken;
    String otherTeam;
    String otherSprint;

    @BeforeEach
    void twoTeams() {
        ownerToken = newUser("owner");
        ownerTeam = teamOf(ownerToken);
        ownerSprint = newSprint(ownerToken, ownerTeam, "Geheim");
        ownerTask = newTask(ownerToken, ownerSprint);
        otherToken = newUser("other");
        otherTeam = teamOf(otherToken);
        otherSprint = newSprint(otherToken, otherTeam, "Fremd");
    }

    @Test
    void ownTeamCanReadAndChangeItsSprint() {
        assertThat(call(HttpMethod.GET, ownerTeam, "/" + ownerSprint, ownerToken, null)).isEqualTo(HttpStatus.OK);
        assertThat(call(HttpMethod.PUT, ownerTeam, "/" + ownerSprint, ownerToken, Map.of("name", "Neu")))
                .isEqualTo(HttpStatus.OK);
        assertThat(sprintName()).isEqualTo("Neu");
    }

    @Test
    void nonMemberCannotReadOrChangeViaForeignTeamPath() {
        assertThat(call(HttpMethod.GET, ownerTeam, "/" + ownerSprint, otherToken, null)).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(call(HttpMethod.PUT, ownerTeam, "/" + ownerSprint, otherToken, Map.of("name", "Gekapert")))
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(sprintName()).isEqualTo("Geheim");
    }

    @Test
    void foreignSprintIsNotFoundViaOwnTeamPath() {
        String path = "/" + ownerSprint;
        assertThat(call(HttpMethod.GET, otherTeam, path, otherToken, null)).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.GET, otherTeam, path + "/burndown", otherToken, null)).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.PUT, otherTeam, path, otherToken, Map.of("name", "Gekapert")))
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.PATCH, otherTeam, path + "/status", otherToken, Map.of("status", "COMPLETED")))
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(sprintName()).isEqualTo("Geheim");
        assertThat(jdbc.queryForObject("SELECT status FROM sprints WHERE id = ?", String.class,
                UUID.fromString(ownerSprint))).isEqualTo("PLANNED");
    }

    @Test
    void foreignTaskCannotBePulledIntoOwnSprintOrBacklog() {
        assertThat(call(HttpMethod.POST, otherTeam, "/" + otherSprint + "/tasks/" + ownerTask, otherToken, null))
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.DELETE, otherTeam, "/" + otherSprint + "/tasks/" + ownerTask, otherToken, null))
                .isEqualTo(HttpStatus.NOT_FOUND);
        call(HttpMethod.POST, otherTeam, "/plan", otherToken, Map.of("name", "Plan",
                "startDate", LocalDate.now().plusDays(30).toString(),
                "endDate", LocalDate.now().plusDays(40).toString(),
                "taskIds", List.of(ownerTask)));
        assertThat(taskSprint()).isEqualTo(ownerSprint);
    }

    @Test
    void foreignTaskCannotBeReordered() {
        jdbc.update("UPDATE tasks SET position = 7 WHERE id = ?", UUID.fromString(ownerTask));
        call(HttpMethod.PATCH, otherTeam, "/" + otherSprint + "/tasks/reorder", otherToken,
                Map.of("taskIds", List.of(ownerTask)));
        call(HttpMethod.PATCH, otherTeam, "/" + ownerSprint + "/tasks/reorder", otherToken,
                Map.of("taskIds", List.of(ownerTask)));
        assertThat(jdbc.queryForObject("SELECT position FROM tasks WHERE id = ?", Integer.class,
                UUID.fromString(ownerTask))).isEqualTo(7);
    }

    @Test
    void ownTaskMovesBetweenSprintAndBacklogAndCanBePlanned() {
        String path = "/" + ownerSprint + "/tasks/" + ownerTask;
        assertThat(call(HttpMethod.DELETE, ownerTeam, path, ownerToken, null)).isEqualTo(HttpStatus.OK);
        assertThat(taskSprint()).isNull();
        assertThat(call(HttpMethod.POST, ownerTeam, path, ownerToken, null)).isEqualTo(HttpStatus.OK);
        assertThat(taskSprint()).isEqualTo(ownerSprint);
        assertThat(call(HttpMethod.PATCH, ownerTeam, "/" + ownerSprint + "/tasks/reorder", ownerToken,
                Map.of("taskIds", List.of(ownerTask)))).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.POST, ownerTeam, "/plan", ownerToken, Map.of("name", "Plan",
                "startDate", LocalDate.now().plusDays(30).toString(),
                "endDate", LocalDate.now().plusDays(40).toString(),
                "taskIds", List.of(ownerTask)))).isEqualTo(HttpStatus.OK);
        assertThat(taskSprint()).isNotEqualTo(ownerSprint);
    }

    private String newUser(String prefix) {
        String unique = prefix + UUID.randomUUID().toString().substring(0, 8);
        return (String) register(unique + "@example.com", unique, "password123").get("token");
    }

    private String teamOf(String token) {
        return (String) ((List<Map<String, Object>>) get("/users/me/teams", token, List.class)).get(0).get("id");
    }

    private String newSprint(String token, String teamId, String name) {
        return (String) post("/teams/" + teamId + "/sprints", Map.of("name", name,
                "startDate", LocalDate.now().toString(),
                "endDate", LocalDate.now().plusDays(14).toString()), token, Map.class).getBody().get("id");
    }

    private String newTask(String token, String sprintId) {
        return (String) post("/tasks", Map.of("title", "Aufgabe", "priority", "MEDIUM",
                "column", "REQUIREMENT_ENGINEER", "sprintId", sprintId), token, Map.class).getBody().get("id");
    }

    private HttpStatus call(HttpMethod method, String teamId, String path, String token, Object body) {
        ResponseEntity<String> response = restTemplate.exchange(baseUrl() + "/teams/" + teamId + "/sprints" + path,
                method, new HttpEntity<>(body, authHeaders(token)), String.class);
        return HttpStatus.valueOf(response.getStatusCode().value());
    }

    private String sprintName() {
        return jdbc.queryForObject("SELECT name FROM sprints WHERE id = ?", String.class, UUID.fromString(ownerSprint));
    }

    private String taskSprint() {
        UUID id = jdbc.queryForObject("SELECT sprint_id FROM tasks WHERE id = ?", UUID.class, UUID.fromString(ownerTask));
        return id == null ? null : id.toString();
    }
}
