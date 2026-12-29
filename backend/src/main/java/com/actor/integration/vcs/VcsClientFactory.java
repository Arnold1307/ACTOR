package com.actor.integration.vcs;

import com.actor.integration.vcs.VcsConnection;
import com.actor.integration.vcs.VcsProvider;
import com.actor.shared.service.EncryptionService;
import org.springframework.stereotype.Component;

@Component
public class VcsClientFactory {

    private final EncryptionService encryptionService;
    private final GitHubClient gitHubClient;
    private final GitLabClient gitLabClient;

    public VcsClientFactory(EncryptionService encryptionService, GitHubClient gitHubClient,
                             GitLabClient gitLabClient) {
        this.encryptionService = encryptionService;
        this.gitHubClient = gitHubClient;
        this.gitLabClient = gitLabClient;
    }

    public VcsClient getClient(VcsConnection connection) {
        return getClient(connection.getProvider(), encryptionService.decrypt(connection.getAccessToken()));
    }

    public VcsClient getClient(VcsProvider provider, String token) {
        return switch (provider) {
            case GITHUB -> gitHubClient.withToken(token);
            case GITLAB -> gitLabClient.withToken(token);
            case BITBUCKET -> throw new UnsupportedOperationException("Bitbucket support not yet implemented");
        };
    }
}
