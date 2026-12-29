package com.actor.work.agent;

import com.actor.identity.user.UserService;
import com.actor.llm.LlmClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FeatureSummaryServiceTest {

    @Mock LlmClient llmClient;
    @Mock UserService userService;
    @InjectMocks FeatureSummaryService service;

    @Test
    void summarize_parsesProseAndFilesFromLlmJson() {
        UUID userId = UUID.randomUUID();
        when(userService.getLlmApiKey(userId)).thenReturn("sk-test");
        when(userService.getLlmModel(userId)).thenReturn("claude-3-5-haiku-20241022");
        when(llmClient.chat(eq("sk-test"), eq("claude-3-5-haiku-20241022"), anyString(), anyString()))
                .thenReturn("""
                        {
                          "prose": "I added a login page with email and password fields.",
                          "files": [
                            {"path": "src/pages/Login.tsx", "changeType": "NEW", "description": "Login form component"},
                            {"path": "src/router.tsx",      "changeType": "EDIT", "description": "Added /login route"}
                          ]
                        }
                        """);

        FeatureSummaryDto dto = service.summarize(
                "Add login page",
                List.of(
                        new ChangedFile("src/pages/Login.tsx", "NEW"),
                        new ChangedFile("src/router.tsx", "EDIT")
                ),
                userId
        );

        assertThat(dto.prose()).isEqualTo("I added a login page with email and password fields.");
        assertThat(dto.files()).hasSize(2);
        assertThat(dto.files().get(0).path()).isEqualTo("src/pages/Login.tsx");
        assertThat(dto.files().get(0).changeType()).isEqualTo("NEW");
        assertThat(dto.files().get(0).description()).isEqualTo("Login form component");
        assertThat(dto.files().get(1).path()).isEqualTo("src/router.tsx");
    }

    @Test
    void summarize_returnsFallbackWhenLlmResponseIsInvalidJson() {
        UUID userId = UUID.randomUUID();
        when(userService.getLlmApiKey(userId)).thenReturn("sk-test");
        when(userService.getLlmModel(userId)).thenReturn("claude-3-5-haiku-20241022");
        when(llmClient.chat(any(), any(), any(), any())).thenReturn("Sorry, I cannot help with that.");

        List<ChangedFile> files = List.of(new ChangedFile("src/App.tsx", "EDIT"));
        FeatureSummaryDto dto = service.summarize("Edit app", files, userId);

        assertThat(dto.prose()).isNotBlank();
        assertThat(dto.files()).hasSize(1);
        assertThat(dto.files().get(0).path()).isEqualTo("src/App.tsx");
    }
}
