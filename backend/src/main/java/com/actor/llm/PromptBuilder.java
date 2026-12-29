package com.actor.llm;

import org.springframework.stereotype.Component;

@Component
public class PromptBuilder {

    public String buildAgentPrompt(String taskTitle, String taskDescription, String userMessage) {
        StringBuilder user = new StringBuilder();
        user.append(taskTitle).append("\n\n");
        if (taskDescription != null && !taskDescription.isBlank()) {
            user.append(taskDescription).append("\n\n");
        }
        if (userMessage != null && !userMessage.isBlank()) {
            user.append(userMessage);
        }
        return user.toString();
    }

    public String buildSystemPrompt(String agentPrompt, String ragContext) {
        StringBuilder sb = new StringBuilder(agentPrompt);
        if (ragContext != null && !ragContext.isBlank()) {
            sb.append("\n\nRelevanter Kontext:\n").append(ragContext);
        }
        sb.append("\n\nAntworte immer auf Deutsch.");
        return sb.toString();
    }

    public String buildCoderPrompt(String taskTitle, String taskDescription,
                                   String message, String docContext, String projectPath) {
        StringBuilder user = new StringBuilder();
        user.append(taskTitle).append("\n\n");
        if (taskDescription != null && !taskDescription.isBlank()) {
            user.append(taskDescription).append("\n\n");
        }
        if (projectPath != null && !projectPath.isBlank()) {
            user.append("Projektpfad: ").append(projectPath).append("\n\n");
        }
        if (docContext != null && !docContext.isBlank()) {
            user.append("Angehängte Dokumente:\n").append(docContext).append("\n\n");
        }
        if (message != null && !message.isBlank()) {
            user.append(message).append("\n\n");
        }
        user.append("Erstelle vollständigen, lauffähigen Code.\n");
        user.append("Antworte ausschließlich mit Code-Blöcken.\n");
        user.append("Verwende ```filename:src/path/File.java Format.\n");
        return user.toString();
    }
}
