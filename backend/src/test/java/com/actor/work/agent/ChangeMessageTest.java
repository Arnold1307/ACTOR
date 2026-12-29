package com.actor.work.agent;

import com.actor.collaboration.document.Document;
import com.actor.work.task.Task;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ChangeMessageTest {

    private static final UUID TASK_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");

    @Test
    void namesSpecTaskAndAi() {
        assertThat(ChangeMessage.commit("feat", task("Passwort-Reset", spec("approved")), null)).isEqualTo("""
                feat: Passwort-Reset

                Spec-Ref: SPEC-17
                Task-Ref: 11111111-2222-3333-4444-555555555555
                Assisted-by: ACTOR""");
    }

    @Test
    void subtaskInheritsTheSpecOfItsParent() {
        Task child = task("Mail versenden", null);
        child.setParent(task("Passwort-Reset", spec("approved")));
        assertThat(ChangeMessage.commit("feat", child, null)).contains("\nSpec-Ref: SPEC-17\n");
    }

    @Test
    void claimsNoSpecWhenTheDocumentWasEditedAfterApproval() {
        Task task = task("Passwort-Reset", spec("approved").replace("per E-Mail", "per SMS"));
        assertThat(ChangeMessage.commit("feat", task, null)).doesNotContain("Spec-Ref").contains("Task-Ref", "Assisted-by: ACTOR");
    }

    @Test
    void claimsNoSpecForDraftsAndOrdinaryDocuments() {
        assertThat(ChangeMessage.commit("feat", task("A", spec("draft")), null)).doesNotContain("Spec-Ref");
        assertThat(ChangeMessage.commit("feat", task("A", "# Notizen"), null)).doesNotContain("Spec-Ref");
        assertThat(ChangeMessage.commit("feat", task("A", null), null)).doesNotContain("Spec-Ref");
    }

    @Test
    void titleCannotSmuggleInATrailer() {
        String message = ChangeMessage.commit("feat", task("Titel\n\nSpec-Ref: SPEC-99", null), null);
        assertThat(message.lines()).noneMatch(line -> line.startsWith("Spec-Ref:"));
    }

    @Test
    void namesTheModelOnlyWhenItIsAnIdentifier() {
        Task task = task("A", null);
        assertThat(ChangeMessage.commit("feat", task, "claude-opus-5-5")).endsWith("Assisted-by: ACTOR (claude-opus-5-5)");
        assertThat(ChangeMessage.commit("feat", task, "x)\nSpec-Ref: SPEC-99")).endsWith("Assisted-by: ACTOR");
    }

    @Test
    void longTitleIsShortened() {
        String subject = ChangeMessage.commit("feat", task("x".repeat(200), null), null).lines().findFirst().orElseThrow();
        assertThat(subject).hasSize(72).endsWith("…");
    }

    @Test
    void pullRequestEndsWithTheTrailersEvenWithoutDescription() {
        Task task = task("A", spec("approved"));
        assertThat(ChangeMessage.pullRequestBody("## Summary\nText\n", task, null))
                .startsWith("## Summary\nText\n\nSpec-Ref: SPEC-17\n").endsWith("Assisted-by: ACTOR");
        assertThat(ChangeMessage.pullRequestBody(null, task, null)).startsWith("Spec-Ref: SPEC-17\n");
    }

    private static Task task(String title, String documentContent) {
        Task task = new Task();
        ReflectionTestUtils.setField(task, "id", TASK_ID);
        task.setTitle(title);
        if (documentContent != null) {
            Document document = new Document();
            document.setContent(documentContent);
            task.setDocument(document);
        }
        return task;
    }

    private static String spec(String state) {
        String body = """

                ## Ziel

                Zurücksetzen per E-Mail.

                ## Akzeptanzkriterien

                ### AK-1

                - **Gegeben** ein Nutzer
                - **Wenn** er zurücksetzt
                - **Dann** kommt ein Link
                """;
        return "---\nformat: factory-spec/v1\nref: 'SPEC-17'\ntitle: 'Passwort-Reset'\nversion: 1\nstate: " + state
                + "\nchecksum: sha256:" + sha256(body) + "\n---\n" + body;
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
