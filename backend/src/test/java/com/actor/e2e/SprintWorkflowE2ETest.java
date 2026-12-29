package com.actor.e2e;

import com.actor.AbstractIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SuppressWarnings("unchecked")
@Tag("docker")
class SprintWorkflowE2ETest extends AbstractIntegrationTest {

    @Test
    void fullSprintWorkflow_happyPath() {

        // ── Step 1: Register user — get token + teamId ─────────────────────────
        Map<String, Object> auth = register("e2euser@example.com", "e2euser", "password123");
        String token = (String) auth.get("token");
        assertThat(token).isNotNull();

        List<Map<String, Object>> teams =
                (List<Map<String, Object>>) get("/users/me/teams", token, List.class);
        assertThat(teams).isNotEmpty();
        String teamId = (String) teams.get(0).get("id");
        assertThat(teamId).isNotNull();

        // ── Step 2: Create a sprint ────────────────────────────────────────────
        Map<String, Object> sprintReq = Map.of(
                "name", "E2E Sprint",
                "goal", "Full workflow coverage",
                "startDate", LocalDate.now().toString(),
                "endDate", LocalDate.now().plusDays(14).toString()
        );
        ResponseEntity<Map> sprintResponse = restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/sprints",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(sprintReq, authHeaders(token)),
                Map.class
        );
        assertThat(sprintResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> sprint = sprintResponse.getBody();
        assertThat(sprint).isNotNull();
        assertThat(sprint.get("name")).isEqualTo("E2E Sprint");
        String sprintId = (String) sprint.get("id");
        assertThat(sprintId).isNotNull();

        // ── Step 3: Create a task in the sprint ───────────────────────────────
        Map<String, Object> taskReq = Map.of(
                "title", "E2E Task",
                "description", "Task created by E2E test",
                "priority", "HIGH",
                "column", "ANALYST",
                "sprintId", sprintId
        );
        ResponseEntity<Map> taskResponse = restTemplate.exchange(
                baseUrl() + "/tasks",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(taskReq, authHeaders(token)),
                Map.class
        );
        assertThat(taskResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> task = taskResponse.getBody();
        assertThat(task).isNotNull();
        assertThat(task.get("title")).isEqualTo("E2E Task");
        assertThat(task.get("column")).isEqualTo("ANALYST");
        String taskId = (String) task.get("id");
        assertThat(taskId).isNotNull();

        // ── Step 4: Move task to next column ──────────────────────────────────
        Map<String, Object> moveReq = Map.of("column", "ARCHITECT");
        ResponseEntity<Map> moveResponse = restTemplate.exchange(
                baseUrl() + "/tasks/" + taskId + "/column",
                HttpMethod.PATCH,
                new org.springframework.http.HttpEntity<>(moveReq, authHeaders(token)),
                Map.class
        );
        assertThat(moveResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> movedTask = moveResponse.getBody();
        assertThat(movedTask).isNotNull();
        assertThat(movedTask.get("column")).isEqualTo("ARCHITECT");

        // ── Step 5: Add a comment ─────────────────────────────────────────────
        Map<String, Object> commentReq = Map.of("content", "E2E comment on task");
        ResponseEntity<Map> commentResponse = restTemplate.exchange(
                baseUrl() + "/tasks/" + taskId + "/comments",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(commentReq, authHeaders(token)),
                Map.class
        );
        assertThat(commentResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> comment = commentResponse.getBody();
        assertThat(comment).isNotNull();
        assertThat(comment.get("content")).isEqualTo("E2E comment on task");

        // ── Step 6: Send a team message ───────────────────────────────────────
        Map<String, Object> msgReq = Map.of("content", "E2E test message in channel");
        ResponseEntity<Map> msgResponse = restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/messages",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(msgReq, authHeaders(token)),
                Map.class
        );
        assertThat(msgResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> sentMsg = msgResponse.getBody();
        assertThat(sentMsg).isNotNull();
        assertThat(sentMsg.get("content")).isEqualTo("E2E test message in channel");

        // ── Step 7: GET /tasks/{taskId} — assert final state ──────────────────
        ResponseEntity<Map> finalTaskResponse = restTemplate.exchange(
                baseUrl() + "/tasks/" + taskId,
                HttpMethod.GET,
                new org.springframework.http.HttpEntity<>(authHeaders(token)),
                Map.class
        );
        assertThat(finalTaskResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> finalTask = finalTaskResponse.getBody();
        assertThat(finalTask).isNotNull();
        assertThat(finalTask.get("column")).isEqualTo("ARCHITECT");

        List<Map<String, Object>> comments =
                (List<Map<String, Object>>) finalTask.get("comments");
        assertThat(comments).isNotNull().hasSize(1);
        assertThat(comments.get(0).get("content")).isEqualTo("E2E comment on task");

        // ── Step 8: GET /teams/{teamId}/messages — assert message is there ─────
        List<Map<String, Object>> messages =
                (List<Map<String, Object>>) get("/teams/" + teamId + "/messages", token, List.class);
        assertThat(messages).isNotEmpty();
        assertThat(messages.stream()
                .anyMatch(m -> "E2E test message in channel".equals(m.get("content"))))
                .isTrue();
    }
}
