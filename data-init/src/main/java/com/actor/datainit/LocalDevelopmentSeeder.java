package com.actor.datainit;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@Component
public class LocalDevelopmentSeeder {

    public record User(String id, String name, String role) {}

    public record Record(String kind, String id) {}

    public record UseCase(String id, String scenario, String title, List<String> userIds, List<Record> records) {}

    public String seed(Path directory) {
        try {
            Files.createDirectories(directory);
            String manifest = manifest();
            Files.writeString(directory.resolve("dataset.json"), datasetJson(), StandardCharsets.UTF_8);
            Files.writeString(directory.resolve("manifest.txt"), manifest, StandardCharsets.UTF_8);
            System.out.print(manifest);
            return manifest;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    public List<User> users() {
        return List.of(
            new User("actor-user-alice", "Alice Meyer", "product-owner"),
            new User("actor-user-bob", "Bob Krueger", "developer"),
            new User("actor-user-carol", "Carol Nowak", "reviewer")
        );
    }

    public List<UseCase> useCases() {
        return List.of(
            new UseCase(
                    "actor-uc-spec-import", "spec-import", "Freigegebene Spec ins Team-Board importieren",
                    java.util.List.of("actor-user-alice", "actor-user-bob"),
                    java.util.List.of(new Record("team", "team-nordlicht"), new Record("spec", "spec-checkout-flow"))),
            new UseCase(
                    "actor-uc-design-gate", "design-gate", "Design freigeben bevor der Coder startet",
                    java.util.List.of("actor-user-alice", "actor-user-carol"),
                    java.util.List.of(new Record("task", "task-design-checkout"), new Record("decision", "design-approved"))),
            new UseCase(
                    "actor-uc-review-handoff", "review-handoff", "Pruefstand-Befund an die Aufgabe haengen",
                    java.util.List.of("actor-user-carol", "actor-user-bob"),
                    java.util.List.of(new Record("handoff", "handoff-checkout-1"), new Record("finding", "finding-payment-log")))
        );
    }

    private String manifest() {
        StringBuilder text = new StringBuilder();
        for (User user : users()) {
            text.append("data-init user ").append(user.id()).append(' ').append(user.name()).append('\n');
        }
        for (UseCase useCase : useCases()) {
            text.append("data-init use-case ").append(useCase.id()).append(' ').append(useCase.scenario()).append('\n');
        }
        text.append("data-init ready\n");
        return text.toString();
    }

    private String datasetJson() {
        StringBuilder json = new StringBuilder();
        json.append("{\n  \"users\": [\n");
        List<User> users = users();
        for (int i = 0; i < users.size(); i++) {
            User user = users.get(i);
            json.append("    {\"id\":\"").append(escape(user.id()))
                    .append("\",\"name\":\"").append(escape(user.name()))
                    .append("\",\"role\":\"").append(escape(user.role())).append("\"}");
            json.append(i + 1 < users.size() ? ",\n" : "\n");
        }
        json.append("  ],\n  \"useCases\": [\n");
        List<UseCase> cases = useCases();
        for (int i = 0; i < cases.size(); i++) {
            UseCase useCase = cases.get(i);
            json.append("    {\"id\":\"").append(escape(useCase.id()))
                    .append("\",\"scenario\":\"").append(escape(useCase.scenario()))
                    .append("\",\"title\":\"").append(escape(useCase.title()))
                    .append("\",\"userIds\":[");
            for (int u = 0; u < useCase.userIds().size(); u++) {
                if (u > 0) {
                    json.append(',');
                }
                json.append('\"').append(escape(useCase.userIds().get(u))).append('\"');
            }
            json.append("],\"records\":[");
            for (int r = 0; r < useCase.records().size(); r++) {
                if (r > 0) {
                    json.append(',');
                }
                Record record = useCase.records().get(r);
                json.append("{\"kind\":\"").append(escape(record.kind()))
                        .append("\",\"id\":\"").append(escape(record.id())).append("\"}");
            }
            json.append("]}");
            json.append(i + 1 < cases.size() ? ",\n" : "\n");
        }
        json.append("  ]\n}\n");
        return json.toString();
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
