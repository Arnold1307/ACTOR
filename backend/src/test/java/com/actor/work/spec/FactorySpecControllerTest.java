package com.actor.work.spec;

import com.actor.work.review.ReviewFeedbackController;
import com.actor.work.task.TaskColumn;
import com.actor.work.task.TaskPriority;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class FactorySpecControllerTest {

    private static final String HANDOFF_TOKEN = "test-handoff-token";
    private static final String TOKEN_MESSAGE = "Dienst-Token fehlt oder ist ungültig.";

    @Mock
    private FactorySpecImportService importService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new FactorySpecController(importService, HANDOFF_TOKEN)).build();
        objectMapper = new ObjectMapper();
    }

    @Test
    @DisplayName("POST /api/v1/work/specs/import returns 201 Created and imported details")
    void importSpec_returnsCreated() throws Exception {
        UUID taskId = UUID.randomUUID();
        UUID docId = UUID.randomUUID();
        FactorySpecImportResponse response = new FactorySpecImportResponse(
                taskId, docId, "PROJ-1", "Feature X", 3, "sha256:abc", "[PROJ-1] Feature X",
                TaskPriority.MEDIUM, TaskColumn.REQUIREMENT_ENGINEER
        );

        when(importService.importSpec(any(), any())).thenReturn(response);

        FactorySpecImportRequest request = new FactorySpecImportRequest(
                UUID.randomUUID(), null, null, "---\nformat: factory-spec/v1\ntitle: Feature X\n---\n## Ziel\nX", null, null
        );

        mockMvc.perform(post("/api/v1/work/specs/import")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.taskId").value(taskId.toString()))
                .andExpect(jsonPath("$.ref").value("PROJ-1"))
                .andExpect(jsonPath("$.criteriaCount").value(3))
                .andExpect(jsonPath("$.checksum").value("sha256:abc"));
    }

    @Test
    @DisplayName("POST /api/v1/teams/{teamId}/specs/import with the handoff token returns 201")
    void importSpecForTeam_returnsCreated() throws Exception {
        UUID teamId = UUID.randomUUID();
        UUID taskId = UUID.randomUUID();
        UUID docId = UUID.randomUUID();
        when(importService.importSpec(any(), any())).thenReturn(imported(taskId, docId));

        mockMvc.perform(post("/api/v1/teams/" + teamId + "/specs/import")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.taskId").value(taskId.toString()))
                .andExpect(jsonPath("$.ref").value("PROJ-1"))
                .andExpect(jsonPath("$.criteriaCount").value(3));
    }

    @Test
    @DisplayName("Spec import without the handoff header returns 401 and does not call the service")
    void importSpec_missingHeaderIsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/work/specs/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(TOKEN_MESSAGE));

        mockMvc.perform(post("/api/v1/teams/" + UUID.randomUUID() + "/specs/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(TOKEN_MESSAGE));

        verify(importService, never()).importSpec(any(), any());
    }

    @Test
    @DisplayName("Spec import with an empty or wrong handoff header returns 401")
    void importSpec_wrongHeaderIsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/work/specs/import")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, "")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(TOKEN_MESSAGE))
                .andExpect(content().string(not(containsString(HANDOFF_TOKEN))));

        mockMvc.perform(post("/api/v1/teams/" + UUID.randomUUID() + "/specs/import")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, "other-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(TOKEN_MESSAGE))
                .andExpect(content().string(not(containsString("other-token"))))
                .andExpect(content().string(not(containsString("Exception"))));

        verify(importService, never()).importSpec(any(), any());
    }

    @Test
    @DisplayName("Null, empty, or blank configured token rejects spec import")
    void importSpec_blankConfiguredTokenIsUnauthorized() throws Exception {
        String payload = body();
        for (String configured : new String[] {null, "", "  "}) {
            MockMvc guarded = MockMvcBuilders.standaloneSetup(new FactorySpecController(importService, configured)).build();
            guarded.perform(post("/api/v1/work/specs/import")
                            .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value(TOKEN_MESSAGE));
            guarded.perform(post("/api/v1/teams/" + UUID.randomUUID() + "/specs/import")
                            .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value(TOKEN_MESSAGE));
        }
        verify(importService, never()).importSpec(any(), any());
    }

    private FactorySpecImportResponse imported(UUID taskId, UUID docId) {
        return new FactorySpecImportResponse(
                taskId, docId, "PROJ-1", "Feature X", 3, "sha256:abc", "[PROJ-1] Feature X",
                TaskPriority.MEDIUM, TaskColumn.REQUIREMENT_ENGINEER
        );
    }

    private String body() throws Exception {
        FactorySpecImportRequest request = new FactorySpecImportRequest(
                UUID.randomUUID(), null, null, "---\nformat: factory-spec/v1\ntitle: Feature X\n---\n## Ziel\nX", null, null
        );
        return objectMapper.writeValueAsString(request);
    }
}
