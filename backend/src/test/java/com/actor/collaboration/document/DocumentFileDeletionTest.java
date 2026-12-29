package com.actor.collaboration.document;

import com.actor.identity.user.User;
import com.actor.identity.user.UserRepository;
import com.actor.identity.user.UserRole;
import com.actor.integration.rag.EmbeddingDocumentRepository;
import com.actor.integration.rag.RagIndexingService;
import com.actor.shared.service.FileStorageService;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentFileDeletionTest {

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

    @AfterEach
    void clearTransactionSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void deletesStoredFileOnlyAfterDatabaseTransactionCommits() {
        UUID teamId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        String fileUrl = "/uploads/doc-test.pdf";
        Team team = mock(Team.class);
        User admin = mock(User.class);
        Document document = mock(Document.class);
        when(team.getId()).thenReturn(teamId);
        when(document.getTeam()).thenReturn(team);
        when(document.getScope()).thenReturn(DocumentScope.TEAM);
        when(document.getCreatedBy()).thenReturn(null);
        when(document.getFileUrl()).thenReturn(fileUrl);
        when(document.isRetro()).thenReturn(false);
        when(admin.getRole()).thenReturn(UserRole.ADMIN);
        when(documentRepository.findById(documentId)).thenReturn(Optional.of(document));
        when(userRepository.findById(userId)).thenReturn(Optional.of(admin));
        TransactionSynchronizationManager.initSynchronization();

        service.delete(teamId, documentId, userId);

        verify(documentRepository).delete(document);
        verify(embeddingRepository).deleteBySourceId(documentId);
        verify(fileStorageService, never()).deleteDocument(anyString());

        TransactionSynchronizationManager.getSynchronizations()
                .forEach(TransactionSynchronization::afterCommit);

        verify(fileStorageService).deleteDocument(fileUrl);
    }
}
