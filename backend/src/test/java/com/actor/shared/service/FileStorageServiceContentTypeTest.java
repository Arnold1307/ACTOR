package com.actor.shared.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;

class FileStorageServiceContentTypeTest {

    @Test
    void bekannteEndungenLiefernPassendenContentType() {
        assertThat(FileStorageService.contentTypeFor("user-1.png")).isEqualTo(MediaType.IMAGE_PNG);
        assertThat(FileStorageService.contentTypeFor("team-1.jpg")).isEqualTo(MediaType.IMAGE_JPEG);
        assertThat(FileStorageService.contentTypeFor("team-1.JPEG")).isEqualTo(MediaType.IMAGE_JPEG);
        assertThat(FileStorageService.contentTypeFor("doc-1.pdf")).isEqualTo(MediaType.APPLICATION_PDF);
    }

    @Test
    void unbekannteEndungenSindOctetStream() {
        assertThat(FileStorageService.contentTypeFor("doc-1.html"))
                .isEqualTo(MediaType.APPLICATION_OCTET_STREAM);
        assertThat(FileStorageService.contentTypeFor("doc-1.svg"))
                .isEqualTo(MediaType.APPLICATION_OCTET_STREAM);
        assertThat(FileStorageService.contentTypeFor("noext"))
                .isEqualTo(MediaType.APPLICATION_OCTET_STREAM);
    }
}
