package com.actor.llm;

import com.actor.shared.config.AnthropicConfig;
import io.micrometer.tracing.Tracer;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OpenAiLlmClientTest {

    private final MockWebServer server = new MockWebServer();

    @AfterEach
    void stop() throws Exception {
        server.shutdown();
    }

    @Test
    void gatewayChatSendsDataClassTraceparentAndAlias() throws Exception {
        server.enqueue(new MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody("{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"fertig\"}}]}"));
        server.start();

        AnthropicConfig config = new AnthropicConfig();
        config.setOpenaiBaseUrl(server.url("/llm").toString());
        config.setGatewayToken("service-token");
        config.setGatewayTenantId("a1a1a1a1-0000-4000-8000-000000000001");
        config.setGatewayAlias("standard");
        config.setDataClass("vertraulich");

        OpenAiLlmClient client = new OpenAiLlmClient(config, (Tracer) null);
        String answer = client.chat(null, "qwen/qwen3.6-27b", "system", "frage");

        RecordedRequest request = server.takeRequest();
        assertThat(answer).isEqualTo("fertig");
        assertThat(request.getPath()).isEqualTo("/llm/v1/chat/completions");
        assertThat(request.getHeader("Authorization")).isNull();
        assertThat(request.getHeader(GatewayCallHeaders.HEADER_TOKEN)).isEqualTo("service-token");
        assertThat(request.getHeader(GatewayCallHeaders.HEADER_TENANT))
                .isEqualTo("a1a1a1a1-0000-4000-8000-000000000001");
        assertThat(request.getHeader(GatewayCallHeaders.HEADER_DATA_CLASS)).isEqualTo("vertraulich");
        assertThat(request.getHeader(GatewayCallHeaders.HEADER_SOURCE)).isEqualTo("actor");
        assertThat(request.getHeader(GatewayCallHeaders.HEADER_TRACEPARENT))
                .matches("00-[0-9a-f]{32}-[0-9a-f]{16}-01");
        assertThat(new JSONObject(request.getBody().readUtf8()).getString("model")).isEqualTo("standard");
    }
}
