package com.actor.collaboration.document;

import com.actor.AbstractIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("docker")
class DocumentIntegrationTest extends AbstractIntegrationTest {

    /** S-1: Dokument-Dateien sind ohne Login nicht erreichbar, auch nicht per URL. */
    @Test
    void dokumentDateiUnterUploads_ohneLoginGesperrt() {
        ResponseEntity<String> resp = restTemplate.getForEntity(
                baseUrl() + "/uploads/doc-" + UUID.randomUUID() + ".pdf", String.class);

        assertThat(resp.getStatusCode().value()).isIn(401, 403);
    }

    /** Logos bleiben öffentlich. Fehlt die Datei, kommt 404 und kein Auth-Fehler. */
    @Test
    void logoUnterUploads_bleibtOeffentlich() {
        ResponseEntity<String> resp = restTemplate.getForEntity(
                baseUrl() + "/uploads/team-" + UUID.randomUUID() + ".png", String.class);

        assertThat(resp.getStatusCode().value()).isEqualTo(404);
    }

    @Test
    void dateiDownload_nurMitLoginUndSichtbarkeit() {
        Map<String, Object> auth = register("filedl@example.com", "filedl", "password123");
        String token = (String) auth.get("token");
        var teams = (java.util.List<Map<String, Object>>) get("/users/me/teams", token, java.util.List.class);
        String teamId = (String) teams.get(0).get("id");

        // Upload als multipart/form-data mit Text-Datei
        ByteArrayResource file = new ByteArrayResource("hallo welt".getBytes()) {
            @Override public String getFilename() { return "notiz.txt"; }
        };
        HttpHeaders partHeaders = new HttpHeaders();
        partHeaders.setContentType(MediaType.TEXT_PLAIN);
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("title", "Notiz");
        body.add("file", new HttpEntity<>(file, partHeaders));
        HttpHeaders uploadHeaders = authHeaders(token);
        uploadHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);

        Map<String, Object> doc = restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/documents/upload",
                HttpMethod.POST,
                new HttpEntity<>(body, uploadHeaders),
                Map.class
        ).getBody();
        String docId = (String) doc.get("id");

        // Mit Login: Datei kommt zurück
        ResponseEntity<byte[]> ok = restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/documents/" + docId + "/file",
                HttpMethod.GET,
                new HttpEntity<>(authHeaders(token)),
                byte[].class
        );
        assertThat(ok.getStatusCode().value()).isEqualTo(200);
        assertThat(new String(ok.getBody())).isEqualTo("hallo welt");
        assertThat(ok.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");

        // Ohne Login: keine Datei
        ResponseEntity<String> anonym = restTemplate.getForEntity(
                baseUrl() + "/teams/" + teamId + "/documents/" + docId + "/file", String.class);
        assertThat(anonym.getStatusCode().value()).isIn(401, 403);
    }

    @Test
    void createTextDocument_succeeds() {
        Map<String, Object> auth = register("doctest@example.com", "docuser", "password123");
        String token = (String) auth.get("token");

        var teams = (java.util.List<Map<String, Object>>) get("/users/me/teams", token, java.util.List.class);
        String teamId = (String) teams.get(0).get("id");

        Map<String, Object> docReq = Map.of(
                "title", "Test Document",
                "content", "# Hello\n\nThis is a markdown document.",
                "scope", "TEAM"
        );
        Map<String, Object> doc = restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/documents",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(docReq, authHeaders(token)),
                Map.class
        ).getBody();

        assertThat(doc.get("title")).isEqualTo("Test Document");
        assertThat(doc.get("sourceType")).isEqualTo("TEXT");
        assertThat(doc.get("scope")).isEqualTo("TEAM");
    }

    @Test
    void getVisibleDocuments_filtersByScope() {
        Map<String, Object> auth = register("visdoc@example.com", "visuser", "password123");
        String token = (String) auth.get("token");

        var teams = (java.util.List<Map<String, Object>>) get("/users/me/teams", token, java.util.List.class);
        String teamId = (String) teams.get(0).get("id");

        // Create a TEAM doc
        Map<String, Object> doc1Req = Map.of("title", "Public Doc", "content", "visible", "scope", "TEAM");
        restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/documents",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(doc1Req, authHeaders(token)),
                Map.class
        );

        // Create a PERSONAL doc
        Map<String, Object> doc2Req = Map.of("title", "Private Doc", "content", "hidden", "scope", "PERSONAL");
        restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/documents",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(doc2Req, authHeaders(token)),
                Map.class
        );

        // List documents - should include both for the owner
        // (List.class: GET /documents liefert ein JSON-Array, kein Objekt)
        var docs = (java.util.List<Map<String, Object>>) restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/documents",
                HttpMethod.GET,
                new org.springframework.http.HttpEntity<>(authHeaders(token)),
                java.util.List.class
        ).getBody();

        // Both should be visible to the creator
        assertThat(docs).hasSize(2);
    }
}