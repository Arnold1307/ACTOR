package com.actor.work.task;

import com.actor.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Team-Isolation für Tasks: Ein Nutzer aus einem fremden Team darf eine Task per ID weder lesen,
 * ändern noch löschen. Mitglieder des Teams behalten vollen Zugriff.
 */
class TaskAccessIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void fremderNutzerKannTaskNichtLesenNochVeraendern() {
        Owner owner = ownerWithTask();
        String fremdToken = (String) register(
                "fremd-" + UUID.randomUUID() + "@example.com", "fremd", "password123").get("token");

        ResponseEntity<String> lesen = restTemplate.exchange(
                baseUrl() + "/tasks/" + owner.taskId(), HttpMethod.GET,
                new HttpEntity<>(authHeaders(fremdToken)), String.class);
        assertThat(lesen.getStatusCode().value()).isIn(403, 404);
        assertThat(lesen.getBody()).doesNotContain(owner.title());

        ResponseEntity<String> aendern = restTemplate.exchange(
                baseUrl() + "/tasks/" + owner.taskId(), HttpMethod.PUT,
                new HttpEntity<>(Map.of("title", "gekapert", "column", "CODER"), authHeaders(fremdToken)), String.class);
        assertThat(aendern.getStatusCode().value()).isIn(403, 404);

        ResponseEntity<String> loeschen = restTemplate.exchange(
                baseUrl() + "/tasks/" + owner.taskId(), HttpMethod.DELETE,
                new HttpEntity<>(authHeaders(fremdToken)), String.class);
        assertThat(loeschen.getStatusCode().value()).isIn(403, 404);

        // Der Task ist unverändert und für den Eigentümer weiter lesbar.
        Map<String, Object> unveraendert = get("/tasks/" + owner.taskId(), owner.token(), Map.class);
        assertThat(unveraendert.get("title")).isEqualTo(owner.title());
    }

    @Test
    void fremderNutzerKommtNichtAnAgentErgebnisseZeiterfassungUndAdr() {
        Owner owner = ownerWithTask();
        String fremdToken = (String) register(
                "fremd2-" + UUID.randomUUID() + "@example.com", "fremd2", "password123").get("token");
        String base = baseUrl() + "/tasks/" + owner.taskId();

        ResponseEntity<String> ergebnisse = restTemplate.exchange(
                base + "/agent-results", HttpMethod.GET, new HttpEntity<>(authHeaders(fremdToken)), String.class);
        assertThat(ergebnisse.getStatusCode().value()).isIn(403, 404);

        ResponseEntity<String> zeit = restTemplate.exchange(
                base + "/time/total", HttpMethod.GET, new HttpEntity<>(authHeaders(fremdToken)), String.class);
        assertThat(zeit.getStatusCode().value()).isIn(403, 404);

        ResponseEntity<String> adr = restTemplate.exchange(
                baseUrl() + "/adrs/export/" + owner.taskId(), HttpMethod.POST,
                new HttpEntity<>(authHeaders(fremdToken)), String.class);
        assertThat(adr.getStatusCode().value()).isIn(403, 404);
    }

    @Test
    void adrExportAlleNurFuerAdmin() {
        String token = (String) register(
                "norm-" + UUID.randomUUID() + "@example.com", "norm", "password123").get("token");

        ResponseEntity<String> resp = restTemplate.exchange(
                baseUrl() + "/adrs/export-all", HttpMethod.POST,
                new HttpEntity<>(authHeaders(token)), String.class);

        assertThat(resp.getStatusCode().value()).isEqualTo(403);
    }

    @Test
    void teamMitgliedKannTaskLesen() {
        Owner owner = ownerWithTask();

        Map<String, Object> task = get("/tasks/" + owner.taskId(), owner.token(), Map.class);

        assertThat(task.get("id")).isEqualTo(owner.taskId().toString());
    }

    @Test
    void fremderNutzerKannKeineTaskInFremdemSprintAnlegen() {
        String ownerEmail = "sprint-owner-" + UUID.randomUUID() + "@example.com";
        String ownerToken = (String) register(
                ownerEmail, "sprintowner" + UUID.randomUUID().toString().substring(0, 8), "password123").get("token");
        List<Map<String, Object>> teams = (List<Map<String, Object>>) get("/users/me/teams", ownerToken, List.class);
        String teamId = (String) teams.get(0).get("id");

        Map<String, Object> sprint = post("/teams/" + teamId + "/sprints",
                Map.of("name", "Geschuetzter Sprint",
                        "startDate", LocalDate.now().toString(),
                        "endDate", LocalDate.now().plusDays(14).toString()),
                ownerToken, Map.class).getBody();
        String sprintId = (String) sprint.get("id");

        String fremdToken = (String) register(
                "fremd-sprint-" + UUID.randomUUID() + "@example.com", "fremdsprint", "password123").get("token");

        ResponseEntity<String> fremdVersuch = post("/tasks",
                Map.of("title", "Fremde Sprint-Task", "priority", "HIGH", "column", "ANALYST", "sprintId", sprintId),
                fremdToken, String.class);
        assertThat(fremdVersuch.getStatusCode().value()).isEqualTo(403);

        ResponseEntity<Map> eigentuemerVersuch = post("/tasks",
                Map.of("title", "Eigene Sprint-Task", "priority", "HIGH", "column", "ANALYST", "sprintId", sprintId),
                ownerToken, Map.class);
        assertThat(eigentuemerVersuch.getStatusCode().value()).isEqualTo(200);
        String createdTaskId = (String) eigentuemerVersuch.getBody().get("id");
        Map<String, Object> readBack = get("/tasks/" + createdTaskId, ownerToken, Map.class);
        assertThat(readBack.get("sprintId")).isEqualTo(sprintId);
    }

    @Test
    void designFreigabeGiltAuchBeimAnlegenUndAendern() {
        Owner owner = ownerWithTask();
        List<Map<String, Object>> teams = (List<Map<String, Object>>) get("/users/me/teams", owner.token(), List.class);

        assertThat(post("/teams/" + teams.get(0).get("id") + "/backlog/tasks",
                Map.of("title", "Direkt", "description", "x", "column", "CODER"), owner.token(), String.class)
                .getStatusCode().value()).isEqualTo(409);
        assertThat(post("/tasks", Map.of("title", "Direkt", "priority", "HIGH", "column", "CODER"),
                owner.token(), String.class).getStatusCode().value()).isEqualTo(409);
        assertThat(putColumn(owner, "CODER")).isEqualTo(409);
        assertThat(get("/tasks/" + owner.taskId(), owner.token(), Map.class).get("column"))
                .isEqualTo("REQUIREMENT_ENGINEER");

        jdbcTemplate.update("UPDATE tasks SET design_approved = true WHERE id = ?", owner.taskId());
        assertThat(putColumn(owner, "CODER")).isEqualTo(200);
    }

    private int putColumn(Owner owner, String column) {
        return restTemplate.exchange(baseUrl() + "/tasks/" + owner.taskId(), HttpMethod.PUT,
                new HttpEntity<>(Map.of("column", column), authHeaders(owner.token())), String.class)
                .getStatusCode().value();
    }

    private Owner ownerWithTask() {
        String email = "owner-" + UUID.randomUUID() + "@example.com";
        String token = (String) register(email, "owner" + UUID.randomUUID().toString().substring(0, 8), "password123").get("token");
        List<Map<String, Object>> teams = (List<Map<String, Object>>) get("/users/me/teams", token, List.class);
        String teamId = (String) teams.get(0).get("id");

        String title = "Geheim-" + UUID.randomUUID();
        Map<String, Object> created = post("/teams/" + teamId + "/backlog/tasks",
                Map.of("title", title, "description", "vertraulich"), token, Map.class).getBody();
        return new Owner(token, UUID.fromString((String) created.get("id")), title);
    }

    private record Owner(String token, UUID taskId, String title) {}
}
