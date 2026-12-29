package com.actor.integration.rag;

import com.actor.llm.GatewayCallHeaders;
import com.actor.shared.config.AnthropicConfig;
import io.micrometer.tracing.Tracer;
import okhttp3.*;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
public class EmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingService.class);

    private final AnthropicConfig config;
    private final Tracer tracer;
    private final OkHttpClient httpClient = new OkHttpClient();

    public EmbeddingService(AnthropicConfig config, ObjectProvider<Tracer> tracer) {
        this.config = config;
        this.tracer = tracer.getIfAvailable();
    }

    public float[] embed(String text) {
        if (!config.isGateway() && (config.getOpenaiApiKey() == null || config.getOpenaiApiKey().isBlank())) {
            log.warn("No OpenAI API key configured — skipping embedding");
            return new float[0];
        }

        try {
            JSONObject body = new JSONObject();
            body.put("model", GatewayCallHeaders.embeddingModel(config));
            body.put("input", text);

            String base = config.getOpenaiBaseUrl();
            if (base.endsWith("/")) {
                base = base.substring(0, base.length() - 1);
            }
            Request.Builder builder = new Request.Builder()
                    .url(base + "/v1/embeddings")
                    .addHeader("Content-Type", "application/json");
            GatewayCallHeaders.apply(builder, config, tracer);
            if (!config.isGateway()) {
                builder.addHeader("Authorization", "Bearer " + config.getOpenaiApiKey());
            }
            Request request = builder
                    .post(RequestBody.create(body.toString(), MediaType.parse("application/json")))
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    log.error("Embedding API error: {}", response.code());
                    return new float[0];
                }

                String responseBody = response.body().string();
                JSONObject json = new JSONObject(responseBody);
                JSONArray embeddingArray = json.getJSONArray("data")
                        .getJSONObject(0)
                        .getJSONArray("embedding");

                float[] result = new float[embeddingArray.length()];
                for (int i = 0; i < embeddingArray.length(); i++) {
                    result[i] = (float) embeddingArray.getDouble(i);
                }
                return result;
            }
        } catch (IOException e) {
            log.error("Embedding call failed", e);
            return new float[0];
        }
    }
}
