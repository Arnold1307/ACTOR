package com.actor.integration.vcs;

import com.sun.net.httpserver.HttpServer;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GitLabClientPushTest {

    private final AtomicReference<String> commit = new AtomicReference<>();
    private volatile int fileStatus = 404;
    private HttpServer server;
    private GitLabClient client;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getRawPath();
            int status;
            if (path.endsWith("/merge_requests")) {
                commit.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] answer = "{\"web_url\":\"https://gitlab.example.org/mr/1\"}".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(201, answer.length);
                exchange.getResponseBody().write(answer);
                exchange.close();
                return;
            }
            if (path.endsWith("/repository/commits")) {
                commit.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                status = 201;
            } else {
                status = path.contains("vorhanden.txt") ? 200 : fileStatus;
            }
            exchange.sendResponseHeaders(status, -1);
            exchange.close();
        });
        server.start();
        client = new GitLabClient("http://127.0.0.1:" + server.getAddress().getPort(), "test");
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private void push() {
        client.pushFiles("https://gitlab.example.org/team/app", "actor/task-1", List.of(
                new FileContent("src/vorhanden.txt", "neu"), new FileContent("src/neu.txt", "x")),
                "feat: Reset\n\nSpec-Ref: SPEC-17");
    }

    @Test
    void updatesExistingFilesAndCreatesNewOnes() {
        push();
        JSONObject body = new JSONObject(commit.get());
        JSONArray actions = body.getJSONArray("actions");
        assertThat(actions.getJSONObject(0).getString("action")).isEqualTo("update");
        assertThat(actions.getJSONObject(1).getString("action")).isEqualTo("create");
        assertThat(body.getString("commit_message")).isEqualTo("feat: Reset\n\nSpec-Ref: SPEC-17");
    }

    @Test
    void mergeRequestTargetsTheConfiguredBranch() {
        String url = client.createPullRequest("https://gitlab.example.org/team/app", "actor/task-1", "T", "B", "develop");
        assertThat(url).isEqualTo("https://gitlab.example.org/mr/1");
        assertThat(new JSONObject(commit.get()).getString("target_branch")).isEqualTo("develop");
    }

    @Test
    void stopsWhenGitLabCannotSayWhetherTheFileExists() {
        fileStatus = 500;
        assertThatThrownBy(this::push).hasMessageContaining("500");
        assertThat(commit.get()).isNull();
    }
}
