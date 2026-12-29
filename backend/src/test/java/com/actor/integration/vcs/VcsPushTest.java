package com.actor.integration.vcs;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The HTTP calls of the VCS clients against a local server. */
class VcsPushTest {

    private static final String GITHUB_REPO = "https://github.com/acme/shop";
    private static final String GITLAB_REPO = "https://gitlab.com/acme/shop";

    private final MockWebServer server = new MockWebServer();
    private final String base = server.url("/api").toString();
    private final GitHubClient github = new GitHubClient(base, "t");
    private final GitLabClient gitlab = new GitLabClient(base, "t");

    @AfterEach
    void stop() throws Exception {
        server.close();
    }

    @Test
    void gitlabUpdatesExistingFilesAndCreatesNewOnes() throws Exception {
        respond(200, "");
        respond(404, "");
        respond(201, "{}");

        gitlab.pushFiles(GITLAB_REPO, "actor/task-1",
                List.of(new FileContent("docs/alt es.md", "a"), new FileContent("neu.md", "b")), "msg");

        RecordedRequest check = server.takeRequest();
        assertThat(check.getMethod()).isEqualTo("HEAD");
        assertThat(check.getPath())
                .isEqualTo("/api/projects/acme%2Fshop/repository/files/docs%2Falt%20es.md?ref=actor%2Ftask-1");
        server.takeRequest();
        JSONArray actions = new JSONObject(server.takeRequest().getBody().readUtf8()).getJSONArray("actions");
        assertThat(actions.getJSONObject(0).getString("action")).isEqualTo("update");
        assertThat(actions.getJSONObject(1).getString("action")).isEqualTo("create");
    }

    @Test
    void gitlabDoesNotGuessWhenTheCheckIsRefused() {
        respond(403, "");

        assertThatThrownBy(() -> gitlab.pushFiles(GITLAB_REPO, "b", List.of(new FileContent("a.md", "a")), "msg"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("403");
        assertThat(server.getRequestCount()).isEqualTo(1);
    }

    @Test
    void githubNamesTheStepAndReasonOfARefusedPush() {
        respond(200, "{\"object\":{\"sha\":\"c0\"}}");
        respond(200, "{\"tree\":{\"sha\":\"t0\"}}");
        respond(403, "{\"message\":\"Resource not accessible\"}");

        assertThatThrownBy(() -> github.pushFiles(GITHUB_REPO, "b", List.of(new FileContent("a.md", "a")), "msg"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("GitHub: Dateien anlegen fehlgeschlagen (HTTP 403): Resource not accessible");
    }

    @Test
    void requestsTargetTheGivenBaseBranch() throws Exception {
        respond(201, "{\"html_url\":\"https://github.com/acme/shop/pull/7\"}");
        respond(201, "{\"web_url\":\"https://gitlab.com/acme/shop/-/merge_requests/7\"}");

        assertThat(github.createPullRequest(GITHUB_REPO, "b", "t", "x", "develop")).endsWith("/pull/7");
        assertThat(gitlab.createPullRequest(GITLAB_REPO, "b", "t", "x", "develop")).endsWith("/7");

        assertThat(new JSONObject(server.takeRequest().getBody().readUtf8()).getString("base")).isEqualTo("develop");
        assertThat(new JSONObject(server.takeRequest().getBody().readUtf8()).getString("target_branch"))
                .isEqualTo("develop");
    }

    @Test
    void githubReportsClosedPullRequestsAndTheirChecks() throws Exception {
        respond(200, "{\"state\":\"closed\",\"merged\":false,\"head\":{\"sha\":\"abc\"}}");
        respond(200, "{\"check_runs\":[{\"status\":\"completed\",\"conclusion\":\"failure\"}]}");

        VcsClient.PrInfo info = github.getPullRequestInfo(GITHUB_REPO, 7);

        assertThat(info.status()).isEqualTo("CLOSED");
        assertThat(info.pipelineStatus()).isEqualTo("FAILED");
        server.takeRequest();
        assertThat(server.takeRequest().getPath()).isEqualTo("/api/repos/acme/shop/commits/abc/check-runs");
    }

    @Test
    void providersNameTheirDefaultBranch() throws Exception {
        respond(200, "{\"default_branch\":\"trunk\"}");
        respond(200, "{\"default_branch\":\"develop\"}");
        respond(200, "{\"default_branch\":null}");

        assertThat(github.getDefaultBranch(GITHUB_REPO)).isEqualTo("trunk");
        assertThat(gitlab.getDefaultBranch(GITLAB_REPO)).isEqualTo("develop");
        assertThatThrownBy(() -> gitlab.getDefaultBranch(GITLAB_REPO)).isInstanceOf(IllegalStateException.class);
        assertThat(server.takeRequest().getPath()).isEqualTo("/api/repos/acme/shop");
        assertThat(server.takeRequest().getPath()).isEqualTo("/api/projects/acme%2Fshop");
    }

    @Test
    void repositoryNamesEndingInGitSurvive() {
        assertThat(GitHubClient.extractOwnerRepo("https://github.com/acme/digit")).isEqualTo("acme/digit");
        assertThat(GitHubClient.extractOwnerRepo("https://github.com/acme/shop.git/")).isEqualTo("acme/shop");
    }

    private void respond(int code, String body) {
        server.enqueue(new MockResponse().setResponseCode(code).setBody(body));
    }
}
