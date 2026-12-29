package com.actor.work.agent;

import com.actor.collaboration.document.Document;
import com.actor.work.task.Task;
import de.sdlc.contracts.factoryspec.Checksums;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AgentCommitMessageTest {

    private static final UUID TASK_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");

    private static final String SPEC = signed("""
            ---
            format: factory-spec/v1
            ref: 'SPEC-77'
            title: 'Retry Pipeline'
            version: 1
            state: approved
            checksum: 'sha256:0'
            ---

            ## Ziel

            Fehlgeschlagene Läufe wiederholen.

            ## Akzeptanzkriterien

            ### AK-1

            - **Gegeben** ein fehlgeschlagener Lauf
            - **Wenn** der Nutzer wiederholt
            - **Dann** startet der Lauf neu
            """);

    private static String signed(String markdown) {
        return markdown.replaceFirst("(?m)^checksum:.*$", "checksum: " + Checksums.bodyChecksum(markdown));
    }

    private static Task task(String title, String documentContent) {
        Task task = new Task();
        task.setId(TASK_ID);
        task.setTitle(title);
        if (documentContent != null) {
            Document document = new Document();
            document.setContent(documentContent);
            task.setDocument(document);
        }
        return task;
    }

    @Test
    @DisplayName("Nachricht nennt Aufgabe, Spec und Modell als Trailer")
    void namesSpecTaskAndModel() {
        assertThat(AgentCommitMessage.of("code", task("Retry einbauen", SPEC), "claude-opus-5-5")).isEqualTo("""
                actor code: Retry einbauen

                Spec-Ref: SPEC-77
                Task-Ref: 11111111-2222-3333-4444-555555555555
                Assisted-by: ACTOR (claude-opus-5-5)
                """);
    }

    @Test
    @DisplayName("Kind-Aufgabe aus dem Ticket-Plan erbt die Spec der Elternaufgabe")
    void subtaskUsesSpecOfParent() {
        Task child = task("Teilschritt", null);
        child.setParent(task("[SPEC-77] Retry Pipeline", SPEC));

        assertThat(AgentCommitMessage.of("code", child, "m")).contains("\nSpec-Ref: SPEC-77\n");
    }

    @Test
    @DisplayName("Ohne Spec oder mit veränderter Spec steht kein Spec-Ref in der Nachricht")
    void neverInventsASpecRef() {
        assertThat(AgentCommitMessage.of("code", task("Ohne Spec", null), "m")).doesNotContain("Spec-Ref");
        assertThat(AgentCommitMessage.of("code", task("Notiz", "Normales Dokument"), "m")).doesNotContain("Spec-Ref");
        assertThat(AgentCommitMessage.of("code", task("Geändert", SPEC + "\nNachtrag\n"), "m"))
                .doesNotContain("Spec-Ref");
    }

    @Test
    @DisplayName("Titel und Modell können keine Trailer einschleusen")
    void titleAndModelCannotInjectTrailers() {
        String message = AgentCommitMessage.of("code",
                task("Titel\n\nApproved-by: chef@example.com", null), "m\r\nReviewed-by: x");

        assertThat(message.lines()).noneMatch(line -> line.startsWith("Approved-by") || line.startsWith("Reviewed-by"));
    }

    @Test
    @DisplayName("Nicht erfasstes Modell heißt unbekannt; lange Titel werden gekürzt")
    void unknownModelAndLongTitle() {
        String message = AgentCommitMessage.of("docs", task("x".repeat(300), null), null);

        assertThat(message).contains("Assisted-by: ACTOR (Modell unbekannt)");
        assertThat(message.lines().findFirst().orElseThrow()).hasSize(100);
    }
}
