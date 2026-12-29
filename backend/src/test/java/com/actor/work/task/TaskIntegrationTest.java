package com.actor.work.task;

import com.actor.AbstractIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("docker")
class TaskIntegrationTest extends AbstractIntegrationTest {

    @Test
    void createTaskInSprint_andMove_andAssign() {
        // Register and get team info
        Map<String, Object> auth = register("tasktest@example.com", "taskuser", "password123");
        String token = (String) auth.get("token");
        Map<String, Object> user = (Map<String, Object>) auth.get("user");
        String userId = (String) user.get("id");

        // Get my teams
        var teams = get("/users/me/teams", token, java.util.List.class);

        // Get a team id from user teams - we need to find it
        // Register creates a team, but we need the actual team ID from the sprint creation
        // Let's use the team from the sprint endpoint
        // Actually, let's use the agent seed data and create a sprint under a known team

        // For simplicity, let's find teams from the response
        // The TeamDto has id, name, logoUrl
        var teamList = (java.util.List<Map<String, Object>>) teams;
        assertThat(teamList).isNotEmpty();
        String teamId = (String) teamList.get(0).get("id");

        // Create sprint
        Map<String, Object> sprintReq = Map.of(
                "name", "Sprint 1",
                "goal", "Get things done",
                "startDate", LocalDate.now().toString(),
                "endDate", LocalDate.now().plusDays(14).toString()
        );
        Map<String, Object> sprint = restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/sprints",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(sprintReq, authHeaders(token)),
                Map.class
        ).getBody();
        UUID sprintId = UUID.fromString((String) sprint.get("id"));

        // Create task in sprint
        Map<String, Object> taskReq = Map.of(
                "title", "My Task",
                "description", "Task description",
                "priority", "HIGH",
                "column", "ANALYST",
                "sprintId", sprintId.toString()
        );
        Map<String, Object> task = restTemplate.exchange(
                baseUrl() + "/tasks",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(taskReq, authHeaders(token)),
                Map.class
        ).getBody();
        UUID taskId = UUID.fromString((String) task.get("id"));

        assertThat(task.get("title")).isEqualTo("My Task");
        assertThat(task.get("priority")).isEqualTo("HIGH");
        assertThat(task.get("column")).isEqualTo("ANALYST");

        // Move task to next column
        Map<String, Object> moveReq = Map.of("column", "ARCHITECT");
        Map<String, Object> moved = restTemplate.exchange(
                baseUrl() + "/tasks/" + taskId + "/column",
                HttpMethod.PATCH,
                new org.springframework.http.HttpEntity<>(moveReq, authHeaders(token)),
                Map.class
        ).getBody();

        assertThat(moved.get("column")).isEqualTo("ARCHITECT");

        // Assign task
        Map<String, Object> assignReq = Map.of("userId", userId);
        Map<String, Object> assigned = restTemplate.exchange(
                baseUrl() + "/tasks/" + taskId + "/assign",
                HttpMethod.PATCH,
                new org.springframework.http.HttpEntity<>(assignReq, authHeaders(token)),
                Map.class
        ).getBody();

        assertThat(assigned.get("assigneeUsername")).isEqualTo("taskuser");
    }

    @Test
    void addCommentToTask() {
        Map<String, Object> auth = register("commenter@example.com", "commenter", "password123");
        String token = (String) auth.get("token");
        Map<String, Object> user = (Map<String, Object>) auth.get("user");
        String userId = (String) user.get("id");

        var teams = (java.util.List<Map<String, Object>>) get("/users/me/teams", token, java.util.List.class);
        String teamId = (String) teams.get(0).get("id");

        Map<String, Object> sprintReq = Map.of(
                "name", "Sprint Comment",
                "startDate", LocalDate.now().toString(),
                "endDate", LocalDate.now().plusDays(7).toString()
        );
        Map<String, Object> sprint = restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/sprints",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(sprintReq, authHeaders(token)),
                Map.class
        ).getBody();
        UUID sprintId = UUID.fromString((String) sprint.get("id"));

        Map<String, Object> taskReq = Map.of(
                "title", "Task with comments",
                "priority", "MEDIUM",
                "column", "ANALYST",
                "sprintId", sprintId.toString()
        );
        Map<String, Object> task = restTemplate.exchange(
                baseUrl() + "/tasks",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(taskReq, authHeaders(token)),
                Map.class
        ).getBody();
        UUID taskId = UUID.fromString((String) task.get("id"));

        // Add comment
        Map<String, Object> commentReq = Map.of("content", "This is a test comment");
        Map<String, Object> comment = restTemplate.exchange(
                baseUrl() + "/tasks/" + taskId + "/comments",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(commentReq, authHeaders(token)),
                Map.class
        ).getBody();

        assertThat(comment.get("content")).isEqualTo("This is a test comment");
        assertThat(comment.get("authorType")).isEqualTo("USER");
        assertThat(comment.get("authorUsername")).isEqualTo("commenter");
    }
}