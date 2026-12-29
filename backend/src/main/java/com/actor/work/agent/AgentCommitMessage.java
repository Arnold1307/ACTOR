package com.actor.work.agent;

import com.actor.collaboration.document.Document;
import com.actor.work.task.Task;
import de.sdlc.contracts.factoryspec.FactorySpecException;
import de.sdlc.contracts.factoryspec.FactorySpecParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Commit-Nachricht für von Agenten erzeugte Änderungen. Die Trailer {@code Spec-Ref}, {@code Task-Ref} und
 * {@code Assisted-by} machen die Änderung in Git bis zur Anforderung und zum Modell rückverfolgbar.
 */
final class AgentCommitMessage {

    private static final Logger log = LoggerFactory.getLogger(AgentCommitMessage.class);
    private static final String FORMAT = "factory-spec/v1";
    private static final int MAX_SUBJECT = 100;

    private AgentCommitMessage() {}

    /** @param model Modellkennung oder {@code null}, wenn sie nicht erfasst wurde */
    static String of(String kind, Task task, String model) {
        StringBuilder message = new StringBuilder(subject(kind, task.getTitle())).append("\n\n");
        String specRef = specRef(task);
        if (specRef != null) {
            message.append("Spec-Ref: ").append(specRef).append('\n');
        }
        message.append("Task-Ref: ").append(task.getId()).append('\n');
        String usedModel = singleLine(model);
        return message.append("Assisted-by: ACTOR (")
                .append(usedModel.isEmpty() ? "Modell unbekannt" : usedModel).append(")\n").toString();
    }

    private static String subject(String kind, String title) {
        String subject = "actor " + kind + ": " + singleLine(title);
        return subject.length() <= MAX_SUBJECT ? subject : subject.substring(0, MAX_SUBJECT - 1) + "…";
    }

    /** Zeilenumbrüche würden eigene Trailer in die Nachricht einschleusen. */
    private static String singleLine(String text) {
        return text == null ? "" : text.replaceAll("[\\p{Cntrl}\\u0085\\u2028\\u2029\\s]+", " ").trim();
    }

    /** Kennung der importierten Spec an der Aufgabe selbst oder an der nächsten Elternaufgabe. */
    private static String specRef(Task task) {
        for (Task current = task; current != null; current = current.getParent()) {
            Document document = current.getDocument();
            String content = document == null ? null : document.getContent();
            if (content == null || !content.contains(FORMAT)) {
                continue;
            }
            try {
                String ref = singleLine(FactorySpecParser.parse(content).ref());
                return ref.isEmpty() ? null : ref;
            } catch (FactorySpecException e) {
                // Ein nachträglich geänderter Text ist nicht mehr die freigegebene Spec.
                log.warn("Commit ohne Spec-Ref: Spec an Aufgabe {} ist ungültig: {}", current.getId(), e.getMessage());
                return null;
            }
        }
        return null;
    }
}
