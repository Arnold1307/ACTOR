package com.actor.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "actor.llm")
public class AnthropicConfig {

    private String openaiApiKey;
    private String openaiBaseUrl = "https://openrouter.ai/api";
    private String defaultModel = "claude-sonnet-4-6";
    private String embeddingModel = "text-embedding-3-small";
    private int maxTokens = 4096;
    private String gatewayToken;
    private String gatewayTenantId;
    private String gatewayAlias = "standard";
    private String dataClass = "vertraulich";

    public String getOpenaiApiKey() { return openaiApiKey; }
    public void setOpenaiApiKey(String key) { this.openaiApiKey = key; }

    public boolean isGateway() {
        return gatewayToken != null && !gatewayToken.isBlank();
    }

    public String getGatewayToken() { return gatewayToken; }
    public void setGatewayToken(String gatewayToken) { this.gatewayToken = gatewayToken; }

    public String getGatewayTenantId() { return gatewayTenantId; }
    public void setGatewayTenantId(String gatewayTenantId) { this.gatewayTenantId = gatewayTenantId; }

    public String getGatewayAlias() { return gatewayAlias; }
    public void setGatewayAlias(String gatewayAlias) { this.gatewayAlias = gatewayAlias; }

    public String getDataClass() { return dataClass; }
    public void setDataClass(String dataClass) { this.dataClass = dataClass; }

    public String getOpenaiBaseUrl() { return openaiBaseUrl; }
    public void setOpenaiBaseUrl(String url) { this.openaiBaseUrl = url; }

    public String getDefaultModel() { return defaultModel; }
    public void setDefaultModel(String model) { this.defaultModel = model; }

    public String getEmbeddingModel() { return embeddingModel; }
    public void setEmbeddingModel(String model) { this.embeddingModel = model; }

    public int getMaxTokens() { return maxTokens; }
    public void setMaxTokens(int tokens) { this.maxTokens = tokens; }
}
