package com.actor.work.review;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ReviewFindingDto(
        String id,
        @JsonProperty("rule_id")
        @JsonAlias({"ruleId", "rule"})
        String ruleId,
        String file,
        Integer line,
        String category,
        String severity,
        Double confidence,
        String title,
        String explanation,
        String message,
        String evidence,
        String status
) {
    public String effectiveMessage() {
        if (message != null && !message.isBlank()) return message.trim();
        if (explanation != null && !explanation.isBlank()) return explanation.trim();
        if (title != null && !title.isBlank()) return title.trim();
        return "Befund festgestellt";
    }

    public String effectiveSeverity() {
        if (severity == null || severity.isBlank()) return "MEDIUM";
        return severity.trim().toUpperCase();
    }
}
