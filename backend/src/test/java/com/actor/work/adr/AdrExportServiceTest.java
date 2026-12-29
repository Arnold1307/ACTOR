package com.actor.work.adr;

import com.actor.work.agent.AgentRole;
import com.actor.work.agent.TaskAgentResult;
import com.actor.work.agent.TaskAgentResultRepository;
import com.actor.work.task.Task;
import com.actor.work.task.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdrExportServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskAgentResultRepository agentResultRepository;

    private AdrExportService service;

    @BeforeEach
    void setUp() {
        service = new AdrExportService(taskRepository, agentResultRepository);
    }

    @Test
    @DisplayName("Export ADR for task formats markdown and creates ADR-001.md in target directory")
    void exportAdrForTask_createsAdrFile(@TempDir Path tempDir) throws IOException {
        UUID taskId = UUID.randomUUID();
        Task task = new Task();
        task.setId(taskId);
        task.setTitle("[ARCH-10] Microservice Split");
        task.setDescription("Split monolithic backend into bounded contexts");

        TaskAgentResult result = new TaskAgentResult();
        result.setAgentRole(AgentRole.ARCHITECT);
        result.setTextContent("""
                ## Kontext
                Das Monolith-System skaliert bei Lastspitzen nicht optimal.

                ## Entscheidung
                Einführung einer nach Domänen geschnittenen Modul- und Servicearchitektur.

                ## Konsequenzen
                Bessere Wartbarkeit und unabhängige Deployability, erhöhte Netzwerkkomplexität.
                """);

        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(agentResultRepository.findByTaskIdAndAgentRole(taskId, AgentRole.ARCHITECT)).thenReturn(Optional.of(result));

        Path exported = service.exportAdrForTask(taskId, tempDir);

        assertThat(exported).isNotNull();
        assertThat(exported.getFileName().toString()).isEqualTo("ADR-001.md");
        assertThat(Files.exists(exported)).isTrue();

        String content = Files.readString(exported);
        assertThat(content).contains("# [ADR-001] Microservice Split");
        assertThat(content).contains("Das Monolith-System skaliert");
        assertThat(content).contains("Einführung einer nach Domänen");
        assertThat(content).contains("Bessere Wartbarkeit");
        assertThat(content).contains("ARCHITECT-Agent (ACTOR)");
    }

    @Test
    @DisplayName("Next ADR index increments sequentially based on existing files")
    void determineNextAdrIndex_incrementsBasedOnExistingFiles(@TempDir Path tempDir) throws IOException {
        Files.createFile(tempDir.resolve("ADR-001.md"));
        Files.createFile(tempDir.resolve("ADR-002.md"));
        Files.createFile(tempDir.resolve("ADR-005.md"));

        int nextIndex = service.determineNextAdrIndex(tempDir);
        assertThat(nextIndex).isEqualTo(6);
    }

    @Test
    @DisplayName("Export ADR throws IllegalStateException when task has no ARCHITECT result")
    void exportAdrForTask_throwsWhenNoArchitectResult(@TempDir Path tempDir) {
        UUID taskId = UUID.randomUUID();
        Task task = new Task();
        task.setId(taskId);
        task.setTitle("Design missing task");

        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(agentResultRepository.findByTaskIdAndAgentRole(taskId, AgentRole.ARCHITECT)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.exportAdrForTask(taskId, tempDir))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Keine Architekturentscheidung");
    }

    @Test
    @DisplayName("Export explicit ADR creates valid markdown with provided parameters")
    void exportAdr_explicitParams(@TempDir Path tempDir) throws IOException {
        Path exported = service.exportAdr(
                "Event-Driven Architecture",
                "Asynchrone Kommunikation für Entkopplung erforderlich.",
                "Einführung von Apache Kafka als Event-Bus.",
                "Höhere Skalierbarkeit, Erfordernis für Schema-Registry.",
                "Angenommen",
                null,
                tempDir
        );

        assertThat(exported.getFileName().toString()).isEqualTo("ADR-001.md");
        String content = Files.readString(exported);
        assertThat(content).contains("Event-Driven Architecture");
        assertThat(content).contains("Apache Kafka");
        assertThat(content).contains("Status:** Angenommen");
    }
}
