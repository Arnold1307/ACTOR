package com.actor.work.agent;

import com.actor.identity.user.UserService;
import com.actor.llm.LlmClient;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class FeatureSummaryService {

    private static final java.util.regex.Pattern MARKDOWN_FENCE = java.util.regex.Pattern.compile("^```[a-z]*\\n?|```$");
    private static final Logger log = LoggerFactory.getLogger(FeatureSummaryService.class);

    private final LlmClient llmClient;
    private final UserService userService;

    public FeatureSummaryService(LlmClient llmClient, UserService userService) {
        this.llmClient = llmClient;
        this.userService = userService;
    }

    public FeatureSummaryDto summarize(String taskTitle, List<ChangedFile> changedFiles, UUID userId) {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(changedFiles, "changedFiles");

        String apiKey = userService.getLlmApiKey(userId);
        String model  = userService.getLlmModel(userId);

        String systemPrompt = "You are summarizing code changes for a non-technical reader (Product Owner). " +
                "Be concise, avoid technical jargon, and focus on what the user will experience.";

        String userMessage = buildPrompt(taskTitle, changedFiles);

        try {
            String raw = llmClient.chat(apiKey, model, systemPrompt, userMessage);
            return parseResponse(raw, changedFiles);
        } catch (Exception e) {
            log.warn("FeatureSummaryService: LLM call failed, using fallback. error={}", e.getMessage());
            List<FileSummaryItem> fallback = changedFiles.stream()
                    .map(f -> new FileSummaryItem(f.path(), f.changeType(), ""))
                    .toList();
            return new FeatureSummaryDto("The AI completed the build. Review the changed files below.", fallback);
        }
    }

    private String buildPrompt(String taskTitle, List<ChangedFile> files) {
        String fileList = files.stream()
                .map(f -> "- " + f.changeType() + ": " + f.path())
                .collect(Collectors.joining("\n"));

        return """
                Feature: %s

                Changed files:
                %s

                Respond with JSON only — no markdown fences:
                {"prose":"2-4 sentence plain English summary of what was built","files":[{"path":"...","changeType":"NEW|EDIT|DELETE","description":"one sentence"}]}
                """.formatted(taskTitle, fileList);
    }

    private FeatureSummaryDto parseResponse(String raw, List<ChangedFile> inputFiles) {
        try {
            String json = raw.strip();
            if (json.startsWith("```")) {
                json = MARKDOWN_FENCE.matcher(json).replaceAll("").strip();
            }
            JSONObject obj = new JSONObject(json);
            String prose = obj.getString("prose");
            JSONArray arr = obj.getJSONArray("files");
            List<FileSummaryItem> items = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject f = arr.getJSONObject(i);
                items.add(new FileSummaryItem(
                        f.getString("path"),
                        f.getString("changeType"),
                        f.getString("description")
                ));
            }
            return new FeatureSummaryDto(prose, items);
        } catch (JSONException e) {
            log.warn("FeatureSummaryService: could not parse LLM response as JSON, using fallback. raw={}", raw);
            List<FileSummaryItem> fallback = inputFiles.stream()
                    .map(f -> new FileSummaryItem(f.path(), f.changeType(), ""))
                    .toList();
            return new FeatureSummaryDto("The AI completed the build. Review the changed files below.", fallback);
        }
    }
}
