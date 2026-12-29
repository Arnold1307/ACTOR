package com.actor.integration.mcp;

import com.actor.shared.service.EncryptionService;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * Pins the observable behaviour of {@link McpToolExecutor}: tool catalogue per provider,
 * routing by tool-name prefix, and the HTTP requests sent to configurable servers.
 */
@ExtendWith(MockitoExtension.class)
class McpToolExecutorTest {

    @Mock EncryptionService encryptionService;

    MockWebServer server = new MockWebServer();
    McpToolExecutor executor;

    @BeforeEach
    void setUp() throws IOException {
        server.start();
        executor = new McpToolExecutor(encryptionService);
        lenient().when(encryptionService.decrypt("enc")).thenReturn("secret-token");
    }

    @AfterEach
    void tearDown() throws IOException {
        server.shutdown();
    }

    // ── tool catalogue ───────────────────────────────────────────────────────

    @Test
    void buildDefinitions_listsToolsOfEveryProviderInOrder() {
        List<McpConnection> connections = List.of(
                connection(McpProvider.GITHUB, "https://github.com/acme/app"),
                connection(McpProvider.GITLAB, "https://gitlab.com/acme/app"),
                connection(McpProvider.JIRA, "https://acme.atlassian.net"),
                connection(McpProvider.OBSIDIAN, "http://localhost:27123"),
                connection(McpProvider.CUSTOM, "http://custom"),
                connection(McpProvider.COMPANY_MCP, "http://company-mcp"),
                connection(McpProvider.COMPANY_BRAIN, "http://brain"));

        assertThat(executor.buildDefinitions(connections)).extracting(McpToolDefinition::name).containsExactly(
                "github_search_code", "github_list_pull_requests", "github_get_file", "github_create_issue",
                "gitlab_search_code", "gitlab_list_merge_requests", "gitlab_get_file", "gitlab_create_issue",
                "jira_search_issues", "jira_get_issue", "jira_create_issue", "jira_add_comment",
                "obsidian_search_notes", "obsidian_get_note", "obsidian_write_note",
                "custom_request",
                "company_skill_search", "company_load_skill",
                "brain_search", "brain_resolve_wiki_ref", "brain_read_document", "brain_list_projects",
                "brain_context_for_files");
    }

    @Test
    void buildDefinitions_customToolNamesTheConnection() {
        McpConnection conn = connection(McpProvider.CUSTOM, "http://custom");
        conn.setName("Billing-API");

        assertThat(executor.buildDefinitions(List.of(conn)).get(0).description())
                .isEqualTo("HTTP-Anfrage an Billing-API");
    }

    // ── routing ──────────────────────────────────────────────────────────────

    @Test
    void execute_inactiveConnectionIsIgnored() {
        McpConnection conn = connection(McpProvider.JIRA, url());
        conn.setActive(false);

        assertThat(executor.execute("jira_get_issue", "{}", List.of(conn)))
                .isEqualTo("Keine aktive Verbindung für Provider: JIRA");
    }

    @Test
    void execute_decryptionFailure_returnsMessageWithoutCallingServer() {
        when(encryptionService.decrypt(anyString())).thenThrow(new IllegalStateException("bad key"));

        assertThat(executor.execute("brain_search", "{}", List.of(connection(McpProvider.COMPANY_BRAIN, url()))))
                .isEqualTo("Token-Entschlüsselung fehlgeschlagen.");
        assertThat(server.getRequestCount()).isZero();
    }

    @Test
    void execute_unknownToolOfKnownProvider() {
        assertThat(executor.execute("jira_delete_everything", "{}", List.of(connection(McpProvider.JIRA, url()))))
                .isEqualTo("Unbekanntes JIRA-Tool: jira_delete_everything");
    }

    @Test
    void execute_invalidJsonInputIsTreatedAsEmpty() throws Exception {
        server.enqueue(new MockResponse().setBody("[]"));

        String result = executor.execute("obsidian_search_notes", "not json",
                List.of(connection(McpProvider.OBSIDIAN, url())));

        assertThat(result).isEqualTo("Keine Notizen gefunden für: ");
        assertThat(take().getPath()).isEqualTo("/search/simple/?query=");
    }

    @Test
    void execute_missingServerUrl_returnsConfigurationHint() {
        assertThat(executor.execute("brain_list_projects", "{}", List.of(connection(McpProvider.COMPANY_BRAIN, " "))))
                .isEqualTo("Keine company-brain URL konfiguriert.");
        assertThat(executor.execute("jira_get_issue", "{}", List.of(connection(McpProvider.JIRA, null))))
                .isEqualTo("Keine JIRA-URL konfiguriert.");
    }

    // ── JIRA ─────────────────────────────────────────────────────────────────

    @Test
    void jira_searchUsesBearerTokenAndFormatsIssues() throws Exception {
        server.enqueue(new MockResponse().setBody("""
                {"issues":[{"key":"PROJ-1","fields":{"summary":"Login bricht ab"}}]}"""));

        String result = executor.execute("jira_search_issues", "{\"jql\":\"project=PROJ\",\"maxResults\":50}",
                List.of(connection(McpProvider.JIRA, url() + "/")));

        assertThat(result).isEqualTo("PROJ-1: Login bricht ab\n");
        RecordedRequest req = take();
        assertThat(req.getPath()).isEqualTo("/rest/api/3/search?jql=project%3DPROJ&maxResults=20");
        assertThat(req.getHeader("Authorization")).isEqualTo("Bearer secret-token");
    }

    @Test
    void jira_emailTokenUsesBasicAuth() throws Exception {
        when(encryptionService.decrypt("enc")).thenReturn("me@acme.dev:api-token");
        server.enqueue(new MockResponse().setBody("{\"key\":\"PROJ-2\",\"fields\":{\"summary\":\"S\",\"status\":{\"name\":\"Open\"}}}"));

        String result = executor.execute("jira_get_issue", "{\"key\":\"PROJ-2\"}",
                List.of(connection(McpProvider.JIRA, url())));

        assertThat(result).isEqualTo("Key: PROJ-2\nSummary: S\nStatus: Open\n");
        String expected = "Basic " + Base64.getEncoder()
                .encodeToString("me@acme.dev:api-token".getBytes(StandardCharsets.UTF_8));
        assertThat(take().getHeader("Authorization")).isEqualTo(expected);
    }

    @Test
    void jira_createIssueSendsAtlassianDocument() throws Exception {
        server.enqueue(new MockResponse().setBody("{\"key\":\"PROJ-9\"}"));

        String result = executor.execute("jira_create_issue",
                "{\"project\":\"PROJ\",\"summary\":\"Neu\",\"description\":\"Text\"}",
                List.of(connection(McpProvider.JIRA, url())));

        assertThat(result).isEqualTo("Issue erstellt: PROJ-9 " + url() + "/browse/PROJ-9");
        RecordedRequest req = take();
        assertThat(req.getMethod()).isEqualTo("POST");
        JSONObject fields = new JSONObject(req.getBody().readUtf8()).getJSONObject("fields");
        assertThat(fields.getJSONObject("issuetype").getString("name")).isEqualTo("Story");
        assertThat(fields.getJSONObject("description").getString("type")).isEqualTo("doc");
    }

    // ── Obsidian ─────────────────────────────────────────────────────────────

    @Test
    void obsidian_writeNoteUsesPutWithMarkdown() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(204));

        String result = executor.execute("obsidian_write_note", "{\"path\":\"Daily/heute.md\",\"content\":\"# Hallo\"}",
                List.of(connection(McpProvider.OBSIDIAN, url())));

        assertThat(result).isEqualTo("Notiz gespeichert: Daily/heute.md");
        RecordedRequest req = take();
        assertThat(req.getMethod()).isEqualTo("PUT");
        assertThat(req.getPath()).isEqualTo("/vault/Daily%2Fheute.md");
        assertThat(req.getHeader("Content-Type")).startsWith("text/markdown");
        assertThat(req.getBody().readUtf8()).isEqualTo("# Hallo");
    }

    // ── Custom ───────────────────────────────────────────────────────────────

    @Test
    void custom_getAndPostRequests() throws Exception {
        server.enqueue(new MockResponse().setBody("{\"ok\":true}"));
        server.enqueue(new MockResponse().setBody("created"));
        List<McpConnection> conns = List.of(connection(McpProvider.CUSTOM, url()));

        assertThat(executor.execute("custom_request", "{\"path\":\"/status\"}", conns)).isEqualTo("{\"ok\":true}");
        assertThat(executor.execute("custom_request", "{\"path\":\"/items\",\"method\":\"POST\",\"body\":\"{}\"}", conns))
                .isEqualTo("created");

        RecordedRequest get = take();
        assertThat(get.getMethod()).isEqualTo("GET");
        assertThat(get.getPath()).isEqualTo("/status");
        RecordedRequest post = take();
        assertThat(post.getMethod()).isEqualTo("POST");
        assertThat(post.getPath()).isEqualTo("/items");
    }

    @Test
    void custom_putIsSentAsPut() throws Exception {
        server.enqueue(new MockResponse().setBody("updated"));

        assertThat(executor.execute("custom_request", "{\"path\":\"/items/1\",\"method\":\"PUT\",\"body\":\"{\\\"a\\\":1}\"}",
                List.of(connection(McpProvider.CUSTOM, url())))).isEqualTo("updated");

        RecordedRequest req = take();
        assertThat(req.getMethod()).isEqualTo("PUT");
        assertThat(req.getHeader("Content-Type")).startsWith("application/json");
        assertThat(req.getBody().readUtf8()).isEqualTo("{\"a\":1}");
    }

    @Test
    void custom_pathCannotSendTokenToAnotherHost() {
        List<McpConnection> conns = List.of(connection(McpProvider.CUSTOM, url()));

        for (String path : List.of("@evil.example/steal", ".evil.example/steal", "//evil.example/steal",
                "/x/../../../steal", "relative/path")) {
            assertThat(executor.execute("custom_request", "{\"path\":\"" + path + "\"}", conns))
                    .as(path).startsWith("Ungültiger Pfad");
        }
        assertThat(server.getRequestCount()).isZero();
    }

    @Test
    void custom_unknownMethodIsRejected() {
        assertThat(executor.execute("custom_request", "{\"path\":\"/x\",\"method\":\"DELETE\"}",
                List.of(connection(McpProvider.CUSTOM, url())))).isEqualTo("Nicht unterstützte Methode: DELETE");
        assertThat(server.getRequestCount()).isZero();
    }

    @Test
    void jira_invalidIssueKeyIsRejected() {
        List<McpConnection> conns = List.of(connection(McpProvider.JIRA, url()));

        assertThat(executor.execute("jira_get_issue", "{\"key\":\"../../myself\"}", conns))
                .isEqualTo("Ungültiger Issue-Key: ../../myself");
        assertThat(executor.execute("jira_add_comment", "{\"key\":\"PROJ-1?x=y\",\"body\":\"b\"}", conns))
                .isEqualTo("Ungültiger Issue-Key: PROJ-1?x=y");
        assertThat(server.getRequestCount()).isZero();
    }

    @Test
    void github_userInputIsEncodedIntoQuery() throws Exception {
        GitHubMcpTools github = new GitHubMcpTools(new McpHttp(new okhttp3.OkHttpClient()), url());
        server.enqueue(new MockResponse().setBody("[]"));
        server.enqueue(new MockResponse().setBody("{\"content\":\"\"}"));

        github.execute("github_list_pull_requests", new JSONObject().put("state", "open&per_page=100"),
                "https://github.com/acme/app", "t");
        github.execute("github_get_file", new JSONObject().put("path", "a.md").put("ref", "main&x=1"),
                "https://github.com/acme/app", "t");

        assertThat(take().getPath()).isEqualTo("/repos/acme/app/pulls?state=open%26per_page%3D100&per_page=10");
        assertThat(take().getPath()).isEqualTo("/repos/acme/app/contents/a.md?ref=main%26x%3D1");
    }

    @Test
    void gitlab_userInputIsEncodedIntoQuery() throws Exception {
        GitLabMcpTools gitlab = new GitLabMcpTools(new McpHttp(new okhttp3.OkHttpClient()), url());
        server.enqueue(new MockResponse().setBody("[]"));
        server.enqueue(new MockResponse().setBody("raw"));

        gitlab.execute("gitlab_list_merge_requests", new JSONObject().put("state", "opened&x=1"),
                "https://gitlab.com/acme/app", "t");
        gitlab.execute("gitlab_get_file", new JSONObject().put("path", "a.md").put("ref", "dev&x=1"),
                "https://gitlab.com/acme/app", "t");

        assertThat(take().getPath()).isEqualTo("/projects/acme%2Fapp/merge_requests?state=opened%26x%3D1&per_page=10");
        assertThat(take().getPath()).isEqualTo("/projects/acme%2Fapp/repository/files/a.md/raw?ref=dev%26x%3D1");
    }

    @Test
    void custom_longResponseIsCapped() {
        server.enqueue(new MockResponse().setBody("x".repeat(5000)));

        String result = executor.execute("custom_request", "{\"path\":\"/big\"}",
                List.of(connection(McpProvider.CUSTOM, url())));

        assertThat(result).hasSize(4000 + "\n…[gekürzt]".length()).endsWith("\n…[gekürzt]");
    }

    // ── company-mcp / company-brain ─────────────────────────────────────────

    @Test
    void companyMcp_skillSearchUsesRestEndpoint() throws Exception {
        server.enqueue(new MockResponse().setBody("[{\"name\":\"review\"}]"));

        String result = executor.execute("company_skill_search", "{\"query\":\"code review\",\"type\":\"PROMPT\"}",
                List.of(connection(McpProvider.COMPANY_MCP, url())));

        assertThat(result).isEqualTo("[{\"name\":\"review\"}]");
        RecordedRequest req = take();
        assertThat(req.getPath()).isEqualTo("/api/skills/search?query=code+review&type=PROMPT");
        assertThat(req.getHeader("Authorization")).isEqualTo("Bearer secret-token");
    }

    @Test
    void companyMcp_legacyToolNameStillWorks() throws Exception {
        server.enqueue(new MockResponse().setBody("skill"));

        assertThat(executor.execute("company_mcp_load_skill", "{\"name\":\"tdd\"}",
                List.of(connection(McpProvider.COMPANY_MCP, url())))).isEqualTo("skill");
        assertThat(take().getPath()).isEqualTo("/api/skills/tdd");
    }

    @Test
    void companyBrain_readDocumentBuildsQuery() throws Exception {
        server.enqueue(new MockResponse().setBody("# Architektur"));

        String result = executor.execute("brain_read_document",
                "{\"source\":7,\"path\":\"docs/arch.md\",\"ref\":\"main\"}",
                List.of(connection(McpProvider.COMPANY_BRAIN, url() + "///")));

        assertThat(result).isEqualTo("# Architektur");
        assertThat(take().getPath()).isEqualTo("/api/documents?source=7&path=docs%2Farch.md&ref=main");
    }

    @Test
    void companyBrain_resolveWikiRefWithProject() throws Exception {
        server.enqueue(new MockResponse().setBody("{}"));

        executor.execute("brain_resolve_wiki_ref", "{\"ref\":\"wiki/a.md#b@c\",\"project\":\"grp/app\"}",
                List.of(connection(McpProvider.COMPANY_BRAIN, url())));

        assertThat(take().getPath()).isEqualTo("/api/ref?ref=wiki%2Fa.md%23b%40c&project=grp%2Fapp");
    }

    @Test
    void companyBrain_contextForFilesUsesAuthenticatedMcpAndReturnsText() throws Exception {
        server.enqueue(new MockResponse().setBody("""
                {"jsonrpc":"2.0","id":1,"result":{"isError":false,"content":[{"type":"text","text":"{\\"src/A.java\\":[]}"}]}}"""));
        String result = executor.execute("brain_context_for_files", "{\"paths\":[\"src/A.java\"]}",
                List.of(connection(McpProvider.COMPANY_BRAIN, url())));
        assertThat(result).isEqualTo("{\"src/A.java\":[]}");
        RecordedRequest req = take();
        assertThat(req.getPath()).isEqualTo("/mcp");
        assertThat(req.getHeader("Authorization")).isEqualTo("Bearer secret-token");
        JSONObject body = new JSONObject(req.getBody().readUtf8());
        assertThat(body.getString("method")).isEqualTo("tools/call");
        assertThat(body.getJSONObject("params").getJSONObject("arguments").getJSONArray("paths").getString(0))
                .isEqualTo("src/A.java");
    }

    @Test
    void companyBrain_contextForFilesReportsHttpAndMcpErrors() {
        server.enqueue(new MockResponse().setResponseCode(401));
        server.enqueue(new MockResponse().setBody("""
                {"jsonrpc":"2.0","id":1,"error":{"code":-32602,"message":"invalid paths"}}"""));
        server.enqueue(new MockResponse().setBody("""
                {"jsonrpc":"2.0","id":1,"result":{"isError":true,"content":[{"type":"text","text":"nicht verfügbar"}]}}"""));
        var conns = List.of(connection(McpProvider.COMPANY_BRAIN, url()));
        assertThat(executor.execute("brain_context_for_files", "{\"paths\":[\"a\"]}", conns)).contains("HTTP 401");
        assertThat(executor.execute("brain_context_for_files", "{\"paths\":[\"a\"]}", conns)).contains("invalid paths");
        assertThat(executor.execute("brain_context_for_files", "{\"paths\":[\"a\"]}", conns)).contains("nicht verfügbar");
        assertThat(executor.execute("brain_context_for_files", "{\"paths\":[]}", conns)).containsIgnoringCase("ein bis zehn");
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private String url() {
        String u = server.url("/").toString();
        return u.substring(0, u.length() - 1);
    }

    private RecordedRequest take() throws InterruptedException {
        RecordedRequest req = server.takeRequest(5, TimeUnit.SECONDS);
        assertThat(req).as("request reached the mock server").isNotNull();
        return req;
    }

    private static McpConnection connection(McpProvider provider, String serverUrl) {
        McpConnection conn = new McpConnection();
        conn.setId(UUID.randomUUID());
        conn.setProvider(provider);
        conn.setName(provider.name());
        conn.setServerUrl(serverUrl);
        conn.setPersonalToken("enc");
        conn.setActive(true);
        return conn;
    }
}
