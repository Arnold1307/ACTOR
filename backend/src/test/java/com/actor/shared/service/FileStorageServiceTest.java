package com.actor.shared.service;

import com.actor.shared.config.UploadConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class FileStorageServiceTest {

    @TempDir
    Path uploadDir;

    @Mock
    private ClamAvService clamAvService;

    private FileStorageService service;

    @BeforeEach
    void setUp() throws IOException {
        UploadConfig config = new UploadConfig();
        config.setDir(uploadDir.toString());
        service = new FileStorageService(config, clamAvService);
    }

    @Test
    void store_writesAllowedImageWithGeneratedFilename() throws IOException {
        when(clamAvService.scan(any(byte[].class))).thenReturn(ClamAvService.ScanResult.CLEAN);
        byte[] content = {1, 2, 3, 4};
        MockMultipartFile file = new MockMultipartFile("file", "../../avatar.png", "image/png", content);

        String url = service.store(file, "user-123");

        assertThat(url).matches("/uploads/user-123-[0-9a-f-]{36}\\.png");
        Path storedFile = uploadDir.resolve(url.substring("/uploads/".length()));
        assertThat(Files.readAllBytes(storedFile)).containsExactly(content);
        verify(clamAvService).scan(content);
    }

    @Test
    void store_rejectsEmptyFiles() {
        MockMultipartFile file = new MockMultipartFile("file", "empty.png", "image/png", new byte[0]);

        assertThatThrownBy(() -> service.store(file, "user-123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("File is empty");
    }

    @Test
    void store_rejectsUnsupportedMimeTypes() {
        MockMultipartFile file = new MockMultipartFile("file", "payload.svg", "image/svg+xml", new byte[]{1});

        assertThatThrownBy(() -> service.store(file, "user-123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Only JPEG, PNG, WebP and GIF");
    }

    @Test
    void store_rejectsImagesLargerThanLimit() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "large.png", "image/png", new byte[5 * 1024 * 1024 + 1]);

        assertThatThrownBy(() -> service.store(file, "user-123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("File exceeds 5 MB limit");
    }

    @Test
    void store_rejectsFilesFlaggedAsInfected() {
        when(clamAvService.scan(any(byte[].class))).thenReturn(ClamAvService.ScanResult.INFECTED);
        MockMultipartFile file = new MockMultipartFile("file", "bad.png", "image/png", new byte[]{1, 2});

        assertThatThrownBy(() -> service.store(file, "user-123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("File rejected: virus detected");
        assertThat(uploadDir).isEmptyDirectory();
    }

    @Test
    void storeDocument_resolvesMarkdownTypeFromFilename() throws IOException {
        when(clamAvService.scan(any(byte[].class))).thenReturn(ClamAvService.ScanResult.CLEAN);
        byte[] content = "# notes".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "notes.MD", null, content);

        String url = service.storeDocument(file, "doc");

        assertThat(url).matches("/uploads/doc-[0-9a-f-]{36}\\.md");
        assertThat(Files.readAllBytes(uploadDir.resolve(url.substring("/uploads/".length()))))
                .containsExactly(content);
    }

    @Test
    void storeDocument_rejectsUnsupportedTypes() {
        MockMultipartFile file = new MockMultipartFile("file", "payload.exe", "application/octet-stream", new byte[]{1});

        assertThatThrownBy(() -> service.storeDocument(file, "doc"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Allowed formats: PDF, TXT, MD, DOC, DOCX");
    }

    @Test
    void resolve_rejectsTraversalPath() {
        assertThatThrownBy(() -> service.resolve("../../secret.txt"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid filename");
    }

    @Test
    void deleteDocument_removesGeneratedDocumentAndRejectsOtherFiles() throws IOException {
        Path document = Files.writeString(uploadDir.resolve("doc-test.pdf"), "test");

        service.deleteDocument("/uploads/doc-test.pdf");

        assertThat(document).doesNotExist();
        assertThatThrownBy(() -> service.deleteDocument("/uploads/user-test.png"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid document filename");
    }
}
