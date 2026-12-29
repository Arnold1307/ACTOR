package com.actor.integration.vcs;

import java.time.Instant;
import java.util.List;

public interface VcsClient {
    void createBranch(String repoUrl, String branchName, String fromBranch);
    void pushFiles(String repoUrl, String branchName, List<FileContent> files, String commitMessage);
    String createPullRequest(String repoUrl, String branch, String title, String body, String baseBranch);

    /** The default branch as the provider reports it, not the one stored on the connection. */
    String getDefaultBranch(String repoUrl);

    boolean testConnection(String repoUrl, String token);

    /** Returns raw file content, or null if the file does not exist. */
    default String readFile(String repoUrl, String branch, String filePath) { return null; }

    /** Returns a list of file paths (relative to repo root) under the given directory prefix. */
    default List<String> listFiles(String repoUrl, String branch, String dirPath) { return List.of(); }

    /** Returns branch names for the repository, at most 100. */
    default List<String> listBranches(String repoUrl) {
        return List.of("main");
    }

    default PrInfo getPullRequestInfo(String repoUrl, int prNumber) {
        return new PrInfo("OPEN", null, null, null);
    }

    record PrInfo(
            String status,         // OPEN | MERGED | CLOSED
            String pipelineStatus, // PENDING | RUNNING | SUCCESS | FAILED | null
            String pipelineUrl,
            Instant mergedAt
    ) {}
}
