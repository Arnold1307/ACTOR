package com.actor.work.agent;

import com.actor.collaboration.document.Document;
import com.actor.work.task.Task;
import de.sdlc.contracts.factoryspec.FactorySpecException;
import de.sdlc.contracts.factoryspec.FactorySpecParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Commit-Nachricht und Trailer für Änderungen, die ACTOR in ein Repository schreibt.
 *
 * Die Trailer machen eine KI-Änderung rückverfolgbar: {@code Spec-Ref} nennt die freigegebene Spec,
 * {@code Task-Ref} die Aufgabe, {@code Assisted-by} die KI-Beteiligung. Werkzeuge wie ReleaseProof lesen sie aus Git.
 */
final class ChangeMessage {

    private static final Logger log = LoggerFactory.getLogger(ChangeMessage.class);
    private static final int MAX_SUBJECT = 72;

    private ChangeMessage() {
    }

    static String commit(String type, Task task, String model) {
        // Zeilenumbrüche entfernen, damit ein Titel keine eigenen Trailer einschleusen kann.
        String title = task.getTitle() == null ? "" : task.getTitle().strip().replaceAll("\\s+", " ");
        String subject = title.isEmpty() ? type + ": Aufgabe umsetzen" : type + ": " + title;
        if (subject.length() > MAX_SUBJECT) {
            subject = subject.substring(0, MAX_SUBJECT - 1).stripTrailing() + "…";
        }
        return subject + "\n\n" + trailers(task, model);
    }

    /** Hängt die Trailer ans Ende der PR-Beschreibung, damit sie einen Squash-Merge überstehen. */
    static String pullRequestBody(String body, Task task, String model) {
        String text = body == null ? "" : body.strip();
        return text.isEmpty() ? trailers(task, model) : text + "\n\n" + trailers(task, model);
    }

    private static String trailers(Task task, String model) {
        List<String> lines = new ArrayList<>();
        approvedSpecRef(task).ifPresent(ref -> lines.add("Spec-Ref: " + ref));
        if (task.getId() != null) {
            lines.add("Task-Ref: " + task.getId());
        }
        lines.add(isIdentifier(model) ? "Assisted-by: ACTOR (" + model + ")" : "Assisted-by: ACTOR");
        return String.join("\n", lines);
    }

    /** Nur eine Kennung nach trailer-v1; alles andere gilt als unbekanntes Modell. */
    private static boolean isIdentifier(String model) {
        return model != null && model.matches("[A-Za-z0-9][A-Za-z0-9._-]*");
    }

    /**
     * Kennung der importierten Spec, auch für Teilaufgaben aus dem Ticket-Plan. Wurde das Dokument nach dem Import
     * geändert, stimmt die Prüfsumme nicht mehr: Dann gilt die Freigabe nicht für diesen Inhalt, und es wird kein
     * Bezug behauptet.
     */
    private static Optional<String> approvedSpecRef(Task task) {
        for (Task current = task; current != null; current = current.getParent()) {
            Document document = current.getDocument();
            if (document == null || document.getContent() == null
                    || !document.getContent().contains("format: factory-spec/")) {
                continue;
            }
            try {
                return Optional.of(FactorySpecParser.parse(document.getContent()).requireApproved().ref());
            } catch (FactorySpecException e) {
                log.warn("Kein Spec-Ref für Aufgabe {}: Spec-Dokument {} ist nicht mehr gültig ({})",
                        task.getId(), document.getId(), e.getMessage());
                return Optional.empty();
            }
        }
        return Optional.empty();
    }
}
