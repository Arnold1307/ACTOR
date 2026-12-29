package com.actor.work.receipt;

import com.actor.work.review.ReviewFeedbackController;
import com.actor.work.spec.FactorySpecController;
import com.actor.work.spec.FactorySpecImportRequest;
import com.actor.work.spec.FactorySpecImportResponse;
import com.actor.work.spec.FactorySpecImportService;
import com.actor.work.task.TaskColumn;
import com.actor.work.task.TaskPriority;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import de.sdlc.contracts.events.Receipt;
import de.sdlc.contracts.events.ReceiptStatus;
import de.sdlc.contracts.factoryspec.Checksums;
import de.sdlc.contracts.factoryspec.ErrorCode;
import de.sdlc.contracts.factoryspec.FactorySpecException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class IdempotentHandoffTest {

    private static final String HANDOFF_TOKEN = "test-handoff-token";
    private static final String EVENT_ID_HEADER = "X-SDLC-Event-Id";

    @Mock
    private FactorySpecImportService importService;

    @Mock
    private ReceivedEventRepository receivedEventRepository;

    private ReceiptService receiptService;
    private FactorySpecController controller;
    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    private final ConcurrentHashMap<UUID, ReceivedEvent> storedEvents = new ConcurrentHashMap<>();
    private final AtomicInteger importExecutionCount = new AtomicInteger(0);

    private static final String VALID_SPEC = Checksums.seal("""
            ---
            format: factory-spec/v1
            ref: SPEC-42
            title: Feature 42
            version: 1
            state: approved
            ---

            ## Ziel
            Feature 42 bereitstellen.

            ## Akzeptanzkriterien

            ### AK-1
            - **Gegeben** Anforderung 42
            - **Wenn** aufgerufen
            - **Dann** erfolgt Erfolg
            """);

    private static final String NO_CHECKSUM_SPEC = """
            ---
            format: factory-spec/v1
            ref: SPEC-17
            title: Passwort-Reset
            version: 2
            state: approved
            ---

            ## Ziel
            Passwort per Link zuruecksetzen.

            ## Akzeptanzkriterien

            ### AK-1
            - **Gegeben** Passwort vergessen
            - **Wenn** Zuruecksetzen aufgerufen
            - **Dann** E-Mail erhalten
            """;

    @BeforeEach
    void setUp() {
        storedEvents.clear();
        importExecutionCount.set(0);

        lenient().when(receivedEventRepository.findById(any(UUID.class)))
                .thenAnswer(inv -> Optional.ofNullable(storedEvents.get(inv.getArgument(0, UUID.class))));
        lenient().when(receivedEventRepository.save(any(ReceivedEvent.class)))
                .thenAnswer(inv -> {
                    ReceivedEvent event = inv.getArgument(0, ReceivedEvent.class);
                    storedEvents.put(event.getEventId(), event);
                    return event;
                });
        lenient().when(receivedEventRepository.count()).thenAnswer(inv -> (long) storedEvents.size());

        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        objectMapper.addMixIn(Receipt.class, ReceiptMixin.class);
        var module = new com.fasterxml.jackson.databind.module.SimpleModule();
        module.addSerializer(ReceiptStatus.class, new com.fasterxml.jackson.databind.JsonSerializer<>() {
            @Override
            public void serialize(ReceiptStatus value, com.fasterxml.jackson.core.JsonGenerator gen, com.fasterxml.jackson.databind.SerializerProvider serializers) throws java.io.IOException {
                gen.writeString(value != null ? value.wireValue() : null);
            }
        });
        objectMapper.registerModule(module);

        receiptService = new ReceiptService(receivedEventRepository);
        controller = new FactorySpecController(importService, receiptService, HANDOFF_TOKEN);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(new org.springframework.http.converter.json.MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    @DisplayName("secondDeliveryIsDuplicate: zweimal derselbe Import mit gleicher X-SDLC-Event-Id liefert duplicate und ruft Import nur einmal auf")
    void secondDeliveryIsDuplicate() throws Exception {
        UUID eventId = UUID.randomUUID();
        UUID taskId = UUID.randomUUID();
        UUID docId = UUID.randomUUID();

        when(importService.importSpec(any(), any())).thenAnswer(inv -> {
            importExecutionCount.incrementAndGet();
            return new FactorySpecImportResponse(
                    taskId, docId, "SPEC-42", "Feature 42", 1, "sha256:abc",
                    "[SPEC-42] Feature 42", TaskPriority.MEDIUM, TaskColumn.REQUIREMENT_ENGINEER
            );
        });

        FactorySpecImportRequest request = new FactorySpecImportRequest(
                UUID.randomUUID(), null, null, VALID_SPEC, null, null
        );
        String requestJson = objectMapper.writeValueAsString(request);

        // First delivery: returns 201 Created and receipt status accepted
        mockMvc.perform(post("/api/v1/work/specs/import")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        .header(EVENT_ID_HEADER, eventId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.taskId").value(taskId.toString()))
                .andExpect(jsonPath("$.receipt.event_id").value(eventId.toString()))
                .andExpect(jsonPath("$.receipt.status").value("accepted"));

        assertEquals(1, importExecutionCount.get(), "Spec-Tabelle/Import wurde genau einmal aufgerufen");
        assertEquals(1, storedEvents.size());
        assertEquals("accepted", storedEvents.get(eventId).getStatus());

        // Second delivery with same X-SDLC-Event-Id: returns 200 OK and receipt status duplicate
        mockMvc.perform(post("/api/v1/work/specs/import")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        .header(EVENT_ID_HEADER, eventId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receipt.event_id").value(eventId.toString()))
                .andExpect(jsonPath("$.receipt.status").value("duplicate"));

        assertEquals(1, importExecutionCount.get(), "Spec-Tabelle/Import hat nach wie vor genau eine Zeile / einmal aufgerufen");
    }

    @Test
    @DisplayName("rejectedImportIsReceiptRejected: no-checksum.md liefert receipt.status = rejected mit reason MISSING_CHECKSUM")
    void rejectedImportIsReceiptRejected() throws Exception {
        UUID eventId = UUID.randomUUID();

        when(importService.importSpec(any(), any()))
                .thenThrow(new FactorySpecException(ErrorCode.MISSING_CHECKSUM, "Frontmatter-Feld 'checksum' fehlt"));

        FactorySpecImportRequest request = new FactorySpecImportRequest(
                UUID.randomUUID(), null, null, NO_CHECKSUM_SPEC, null, null
        );

        mockMvc.perform(post("/api/v1/work/specs/import")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        .header(EVENT_ID_HEADER, eventId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.receipt.event_id").value(eventId.toString()))
                .andExpect(jsonPath("$.receipt.status").value("rejected"))
                .andExpect(jsonPath("$.receipt.reason", containsString("MISSING_CHECKSUM")));

        assertEquals(1, storedEvents.size());
        assertEquals("rejected", storedEvents.get(eventId).getStatus());
        assertEquals("MISSING_CHECKSUM", storedEvents.get(eventId).getReason());
    }

    @Test
    @DisplayName("missingEventIdStillWorks: ohne Header -> 2xx, kein Eintrag in received_event, Warnung im Log")
    void missingEventIdStillWorks() throws Exception {
        UUID taskId = UUID.randomUUID();
        UUID docId = UUID.randomUUID();

        when(importService.importSpec(any(), any())).thenAnswer(inv -> {
            importExecutionCount.incrementAndGet();
            return new FactorySpecImportResponse(
                    taskId, docId, "SPEC-42", "Feature 42", 1, "sha256:abc",
                    "[SPEC-42] Feature 42", TaskPriority.MEDIUM, TaskColumn.REQUIREMENT_ENGINEER
            );
        });

        FactorySpecImportRequest request = new FactorySpecImportRequest(
                UUID.randomUUID(), null, null, VALID_SPEC, null, null
        );

        mockMvc.perform(post("/api/v1/work/specs/import")
                        .header(ReviewFeedbackController.HANDOFF_TOKEN_HEADER, HANDOFF_TOKEN)
                        // no X-SDLC-Event-Id header
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.taskId").value(taskId.toString()));

        assertEquals(1, importExecutionCount.get());
        assertEquals(0, storedEvents.size(), "Kein Eintrag in received_event ohne Event-Id");
    }
}
