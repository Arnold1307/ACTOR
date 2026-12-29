package com.actor.collaboration.document;

import com.actor.identity.user.User;
import com.actor.integration.rag.EmbeddingDocumentRepository;
import com.actor.integration.rag.RagIndexingService;
import com.actor.identity.user.UserRepository;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.service.FileStorageService;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Regressionstest für S-1: Dokument-Dateien dürfen nur über die Sichtbarkeitsprüfung
 * von DocumentService.resolveFile() ausgeliefert werden.
 */
@ExtendWith(MockitoExtension.class)
class DocumentFileAccessTest {

    @Mock DocumentRepository documentRepository;
    @Mock DocumentLinkRepository documentLinkRepository;
    @Mock TeamRepository teamRepository;
    @Mock UserRepository userRepository;
    @Mock FileStorageService fileStorageService;
    @Mock RagIndexingService ragIndexingService;
    @Mock EmbeddingDocumentRepository embeddingRepository;
    @Mock MarkdownProcessingService markdownProcessing;
    @Mock DoclingService doclingService;
    @Mock JdbcTemplate jdbcTemplate;

    @InjectMocks DocumentService service;

    private final UUID teamId = UUID.randomUUID();
    private final UUID otherTeamId = UUID.randomUUID();
    private final UUID documentId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    // lenient: findVisible() bricht je nach Fall früh ab, nicht alle Stubs werden gelesen.
    private Document document(Team team, DocumentScope scope, String fileUrl, User creator) {
        Document doc = mock(Document.class);
        lenient().when(documentRepository.findById(documentId)).thenReturn(Optional.of(doc));
        lenient().when(doc.getTeam()).thenReturn(team);
        lenient().when(doc.getScope()).thenReturn(scope);
        lenient().when(doc.getFileUrl()).thenReturn(fileUrl);
        lenient().when(doc.getCreatedBy()).thenReturn(creator);
        return doc;
    }

    private Team team(UUID id) {
        Team team = mock(Team.class);
        lenient().when(team.getId()).thenReturn(id);
        return team;
    }

    @Test
    void liefertPfadFuerSichtbaresTeamDokument() {
        document(team(teamId), DocumentScope.TEAM, "/uploads/doc-abc.pdf", null);
        Path expected = Path.of("uploads", "doc-abc.pdf");
        when(fileStorageService.resolve("doc-abc.pdf")).thenReturn(expected);

        assertThat(service.resolveFile(teamId, documentId, userId)).isEqualTo(expected);
    }

    @Test
    void verweigertDokumentAusAnderemTeam() {
        document(team(otherTeamId), DocumentScope.TEAM, "/uploads/doc-abc.pdf", null);

        assertThatThrownBy(() -> service.resolveFile(teamId, documentId, userId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void verweigertPersoenlichesDokumentFremderNutzer() {
        User owner = mock(User.class);
        when(owner.getId()).thenReturn(UUID.randomUUID());
        document(team(teamId), DocumentScope.PERSONAL, "/uploads/doc-abc.pdf", owner);

        assertThatThrownBy(() -> service.resolveFile(teamId, documentId, userId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void meldetFehlendeDateiAlsNotFound() {
        document(team(teamId), DocumentScope.TEAM, null, null);

        assertThatThrownBy(() -> service.resolveFile(teamId, documentId, userId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("keine Datei");
    }
}
