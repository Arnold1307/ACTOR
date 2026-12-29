package com.actor.work.task;

import com.actor.identity.user.UserService;
import com.actor.llm.LlmClient;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class TitleGenerationService {

    private static final String SYSTEM_PROMPT =
            "Du generierst präzise Task-Titel für ein Software-Entwicklungsteam. " +
            "Erstelle einen klaren, kurzen deutschen Titel auf Basis der Beschreibung. " +
            "Maximal 50 Zeichen. Antworte NUR mit dem Titel — kein Präfix, keine Anführungszeichen, keine Erklärung.";

    private final LlmClient llmClient;
    private final UserService userService;

    public TitleGenerationService(LlmClient llmClient, UserService userService) {
        this.llmClient = llmClient;
        this.userService = userService;
    }

    public String generate(String description, UUID userId) {
        String apiKey = userService.getLlmApiKey(userId);
        String model = userService.getLlmModel(userId);
        String raw = llmClient.chat(apiKey, model, SYSTEM_PROMPT, description);
        String title = raw.strip().replaceAll("^[\"']|[\"']$", "");
        return title.length() > 50 ? title.substring(0, 50) : title;
    }
}
