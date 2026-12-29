package com.actor.llm;

import com.actor.integration.mcp.McpToolDefinition;
import com.actor.shared.config.AnthropicConfig;
import io.micrometer.tracing.Tracer;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okio.BufferedSource;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

@Service
public class OpenAiLlmClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAiLlmClient.class);
    private static final int MAX_TOOL_ROUNDS = 5;

    private final AnthropicConfig config;
    private final Tracer tracer;
    private final OkHttpClient httpClient = new OkHttpClient.Builder()
            .readTimeout(120, TimeUnit.SECONDS)
            .build();
    private final OkHttpClient streamingHttpClient = new OkHttpClient.Builder()
            .readTimeout(120, TimeUnit.SECONDS)
            .build();

    @Autowired
    public OpenAiLlmClient(AnthropicConfig config, ObjectProvider<Tracer> tracer) {
        this(config, tracer.getIfAvailable());
    }

    OpenAiLlmClient(AnthropicConfig config, Tracer tracer) {
        this.config = config;
        this.tracer = tracer;
    }

    @Override
    public String chat(String apiKey, String model, String systemPrompt, String userMessage) {
        String effectiveKey = resolveKey(apiKey);
        requireKey(effectiveKey);

        JSONObject body = new JSONObject()
                .put("model", GatewayCallHeaders.chatModel(config, model))
                .put("messages", buildMessages(systemPrompt, userMessage))
                .put("max_tokens", config.getMaxTokens());

        Request request = post(completionsUrl(), body.toString(), effectiveKey);

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                String errorBody = response.body() != null ? response.body().string() : "";
                log.error("LLM API error: {} {}", response.code(), errorBody);
                throw new IllegalStateException(
                        "LLM-Aufruf fehlgeschlagen (HTTP " + response.code() + "): " + errorBody);
            }
            if (response.body() == null) {
                throw new IllegalStateException("LLM-Aufruf fehlgeschlagen: leere Antwort");
            }
            JSONObject json = new JSONObject(response.body().string());
            return json.getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void chatStream(String apiKey, String model, String systemPrompt, String userMessage,
                           Consumer<String> onToken) {
        String effectiveKey = resolveKey(apiKey);
        if (!config.isGateway() && (effectiveKey == null || effectiveKey.isBlank())) {
            log.warn("No LLM API key for streaming");
            return;
        }

        JSONObject body = new JSONObject()
                .put("model", GatewayCallHeaders.chatModel(config, model))
                .put("messages", buildMessages(systemPrompt, userMessage))
                .put("max_tokens", config.getMaxTokens())
                .put("stream", true);

        Request request = post(completionsUrl(), body.toString(), effectiveKey);

        try (Response response = streamingHttpClient.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                log.error("LLM streaming error: {}", response.code());
                return;
            }
            BufferedSource source = response.body().source();
            while (!source.exhausted()) {
                String line = source.readUtf8Line();
                if (line == null) break;
                if (!line.startsWith("data: ")) continue;
                String data = line.substring(6).trim();
                if ("[DONE]".equals(data)) break;
                try {
                    JSONObject json = new JSONObject(data);
                    JSONArray choices = json.optJSONArray("choices");
                    if (choices == null || choices.isEmpty()) continue;
                    JSONObject delta = choices.getJSONObject(0).optJSONObject("delta");
                    if (delta == null) continue;
                    String content = delta.optString("content", "");
                    if (!content.isEmpty()) onToken.accept(content);
                } catch (Exception e) {
                    log.debug("Unparseable stream chunk: {}", e.getMessage());
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public String chatWithTools(String apiKey, String model, String systemPrompt,
                                 String userMessage, List<McpToolDefinition> tools,
                                 ToolCallExecutor executor) {
        if (tools == null || tools.isEmpty()) {
            return chat(apiKey, model, systemPrompt, userMessage);
        }
        String effectiveKey = resolveKey(apiKey);
        if (!config.isGateway() && (effectiveKey == null || effectiveKey.isBlank())) {
            return chat(apiKey, model, systemPrompt, userMessage);
        }

        JSONArray toolsArray = new JSONArray();
        for (McpToolDefinition def : tools) {
            toolsArray.put(new JSONObject()
                    .put("type", "function")
                    .put("function", new JSONObject()
                            .put("name", def.name())
                            .put("description", def.description())
                            .put("parameters", new JSONObject(def.inputSchemaJson()))));
        }

        JSONArray messages = buildMessages(systemPrompt, userMessage);
        String finalText = "";

        for (int round = 0; round < MAX_TOOL_ROUNDS; round++) {
            JSONObject body = new JSONObject()
                    .put("model", GatewayCallHeaders.chatModel(config, model))
                    .put("messages", messages)
                    .put("max_tokens", config.getMaxTokens())
                    .put("tools", toolsArray);

            Request request = post(completionsUrl(), body.toString(), effectiveKey);

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful() || response.body() == null) {
                    log.error("LLM tool-use error: {}", response.code());
                    break;
                }
                JSONObject json = new JSONObject(response.body().string());
                JSONObject choice = json.getJSONArray("choices").getJSONObject(0);
                String finishReason = choice.optString("finish_reason", "stop");
                JSONObject assistantMsg = choice.getJSONObject("message");

                String content = assistantMsg.optString("content", "");
                if (!content.isEmpty()) finalText = content;

                if (!"tool_calls".equals(finishReason)) break;

                messages.put(assistantMsg);

                JSONArray toolCalls = assistantMsg.optJSONArray("tool_calls");
                if (toolCalls == null) break;

                for (int i = 0; i < toolCalls.length(); i++) {
                    JSONObject toolCall = toolCalls.getJSONObject(i);
                    String toolCallId = toolCall.optString("id");
                    JSONObject function = toolCall.optJSONObject("function");
                    String toolName = function != null ? function.optString("name") : "";
                    String arguments = function != null ? function.optString("arguments", "{}") : "{}";
                    String result;
                    try {
                        result = executor.execute(toolName, arguments);
                    } catch (Exception e) {
                        log.warn("Tool execution failed for {}: {}", toolName, e.getMessage());
                        result = "Error: " + e.getMessage();
                    }
                    messages.put(new JSONObject()
                            .put("role", "tool")
                            .put("tool_call_id", toolCallId)
                            .put("content", result));
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        return finalText;
    }

    private String resolveKey(String apiKey) {
        return (apiKey != null && !apiKey.isBlank()) ? apiKey : config.getOpenaiApiKey();
    }

    private void requireKey(String effectiveKey) {
        if (config.isGateway()) {
            return;
        }
        if (effectiveKey == null || effectiveKey.isBlank()) {
            throw new IllegalStateException(
                    "Kein LLM-API-Key konfiguriert. Bitte unter Einstellungen einen API-Key hinterlegen.");
        }
    }

    private Request post(String url, String json, String effectiveKey) {
        Request.Builder builder = new Request.Builder()
                .url(url)
                .addHeader("Content-Type", "application/json");
        GatewayCallHeaders.apply(builder, config, tracer);
        if (!config.isGateway()) {
            builder.addHeader("Authorization", "Bearer " + effectiveKey);
        }
        return builder.post(RequestBody.create(json, MediaType.parse("application/json"))).build();
    }

    private String completionsUrl() {
        String base = config.getOpenaiBaseUrl();
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + "/v1/chat/completions";
    }

    private JSONArray buildMessages(String systemPrompt, String userMessage) {
        JSONArray messages = new JSONArray();
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            messages.put(new JSONObject().put("role", "system").put("content", systemPrompt));
        }
        messages.put(new JSONObject().put("role", "user").put("content", userMessage));
        return messages;
    }
}
