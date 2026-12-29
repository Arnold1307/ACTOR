package com.actor.work.sprint;

import com.actor.AbstractIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SuppressWarnings("unchecked")
@Tag("docker")
class SprintIntegrationTest extends AbstractIntegrationTest {

    @Test
    void createSprint_succeeds() {
        // Arrange
        Map<String, Object> auth = register("sprintcreate@example.com", "sprintuser", "password123");
        String token = (String) auth.get("token");

        List<Map<String, Object>> teams =
                (List<Map<String, Object>>) get("/users/me/teams", token, List.class);
        String teamId = (String) teams.get(0).get("id");

        // Act
        Map<String, Object> req = Map.of(
                "name", "Sprint Alpha",
                "goal", "Ship MVP",
                "startDate", LocalDate.now().toString(),
                "endDate", LocalDate.now().plusDays(14).toString()
        );
        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/sprints",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(req, authHeaders(token)),
                Map.class
        );

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> sprint = response.getBody();
        assertThat(sprint).isNotNull();
        assertThat(sprint.get("name")).isEqualTo("Sprint Alpha");
        assertThat(sprint.get("goal")).isEqualTo("Ship MVP");
        assertThat(sprint.get("id")).isNotNull();
        assertThat(sprint.get("status")).isEqualTo("PLANNED");
    }

    @Test
    void createOverlappingSprint_returns400() {
        // Arrange
        Map<String, Object> auth = register("sprintoverlap@example.com", "overlapuser", "password123");
        String token = (String) auth.get("token");

        List<Map<String, Object>> teams =
                (List<Map<String, Object>>) get("/users/me/teams", token, List.class);
        String teamId = (String) teams.get(0).get("id");

        // Create first sprint
        Map<String, Object> firstReq = Map.of(
                "name", "Sprint One",
                "startDate", LocalDate.now().toString(),
                "endDate", LocalDate.now().plusDays(14).toString()
        );
        restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/sprints",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(firstReq, authHeaders(token)),
                Map.class
        );

        // Act — create second sprint that overlaps the first
        Map<String, Object> overlappingReq = Map.of(
                "name", "Sprint Two Overlapping",
                "startDate", LocalDate.now().plusDays(7).toString(),
                "endDate", LocalDate.now().plusDays(21).toString()
        );
        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/sprints",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(overlappingReq, authHeaders(token)),
                Map.class
        );

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void getSprintById_succeeds() {
        // Arrange
        Map<String, Object> auth = register("sprintgetbyid@example.com", "getbyiduser", "password123");
        String token = (String) auth.get("token");

        List<Map<String, Object>> teams =
                (List<Map<String, Object>>) get("/users/me/teams", token, List.class);
        String teamId = (String) teams.get(0).get("id");

        // Create sprint
        Map<String, Object> req = Map.of(
                "name", "Sprint Findable",
                "startDate", LocalDate.now().toString(),
                "endDate", LocalDate.now().plusDays(14).toString()
        );
        Map<String, Object> created = restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/sprints",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(req, authHeaders(token)),
                Map.class
        ).getBody();
        String sprintId = (String) created.get("id");

        // Act
        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/sprints/" + sprintId,
                HttpMethod.GET,
                new org.springframework.http.HttpEntity<>(authHeaders(token)),
                Map.class
        );

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> sprint = response.getBody();
        assertThat(sprint).isNotNull();
        assertThat(sprint.get("id")).isEqualTo(sprintId);
        assertThat(sprint.get("name")).isEqualTo("Sprint Findable");
    }
}
