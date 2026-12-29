package com.actor.integration.vcs;

import com.actor.shared.service.EncryptionService;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VcsClientFactoryTest {

    @Mock EncryptionService encryptionService;

    @Test
    void connectionTokenIsDecryptedAndProviderDecidesTheClient() {
        when(encryptionService.decrypt("encrypted")).thenReturn("plain");
        VcsClientFactory factory = new VcsClientFactory(encryptionService, new GitHubClient(), new GitLabClient("http://gitlab"));

        assertThat(factory.getClient(connection(VcsProvider.GITHUB))).isInstanceOf(GitHubClient.class);
        assertThat(factory.getClient(connection(VcsProvider.GITLAB))).isInstanceOf(GitLabClient.class);
        assertThatThrownBy(() -> factory.getClient(connection(VcsProvider.BITBUCKET)))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("Bitbucket support not yet implemented");
    }

    @Test
    void aSecondUserDoesNotReplaceTheTokenOfTheFirst() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            for (int i = 0; i < 4; i++) server.enqueue(new MockResponse().setBody("[]"));
            String base = server.url("/api").toString();
            VcsClientFactory factory = new VcsClientFactory(encryptionService,
                    new GitHubClient(base, null), new GitLabClient(base));

            VcsClient githubAda = factory.getClient(VcsProvider.GITHUB, "ada");
            VcsClient githubBen = factory.getClient(VcsProvider.GITHUB, "ben");
            githubAda.listBranches("https://github.com/acme/shop");
            githubBen.listBranches("https://github.com/acme/shop");
            VcsClient gitlabAda = factory.getClient(VcsProvider.GITLAB, "ada");
            VcsClient gitlabBen = factory.getClient(VcsProvider.GITLAB, "ben");
            gitlabAda.listBranches("https://gitlab.com/acme/shop");
            gitlabBen.listBranches("https://gitlab.com/acme/shop");

            assertThat(server.takeRequest().getHeader("Authorization")).isEqualTo("token ada");
            assertThat(server.takeRequest().getHeader("Authorization")).isEqualTo("token ben");
            assertThat(server.takeRequest().getHeader("PRIVATE-TOKEN")).isEqualTo("ada");
            assertThat(server.takeRequest().getHeader("PRIVATE-TOKEN")).isEqualTo("ben");
        }
    }

    private VcsConnection connection(VcsProvider provider) {
        VcsConnection connection = new VcsConnection();
        connection.setProvider(provider);
        connection.setAccessToken("encrypted");
        return connection;
    }
}
