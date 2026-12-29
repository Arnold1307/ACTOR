package com.actor.integration.harness;

import com.actor.integration.vcs.FileContent;
import com.actor.integration.vcs.GitHubClient;
import com.actor.integration.vcs.GitHubWorkflowJob;
import com.actor.integration.vcs.GitHubWorkflowRun;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class HarnessGitHubGateway {
    public String readRegistry(String repositoryUrl, String branch, String token) {
        GitHubClient client = client(token);
        return client.readFile(repositoryUrl, branch, "harnesses/registry.json");
    }

    public String createRegistryProposal(
            String repositoryUrl,
            String baseBranch,
            String token,
            String branchName,
            String title,
            String description,
            String registryJson
    ) {
        GitHubClient client = client(token);
        client.createBranch(repositoryUrl, branchName, baseBranch);
        client.pushFiles(repositoryUrl, branchName, title, List.of(
                new FileContent("harnesses/registry.json", registryJson)
        ));
        return client.createPullRequest(repositoryUrl, branchName, title, description, baseBranch);
    }

    public List<GitHubWorkflowRun> listWorkflowRuns(String repositoryUrl, String workflowFile, String token) {
        return client(token).listWorkflowRuns(repositoryUrl, workflowFile);
    }

    public List<GitHubWorkflowJob> listWorkflowRunJobs(String repositoryUrl, long runId, String token) {
        return client(token).listWorkflowRunJobs(repositoryUrl, runId);
    }

    private GitHubClient client(String token) {
        return new GitHubClient().withToken(token);
    }
}
