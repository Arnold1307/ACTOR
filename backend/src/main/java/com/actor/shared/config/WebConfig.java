package com.actor.shared.config;

import com.actor.shared.security.RateLimitInterceptor;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final RateLimitInterceptor rateLimitInterceptor;

    public WebConfig(RateLimitInterceptor rateLimitInterceptor) {
        this.rateLimitInterceptor = rateLimitInterceptor;
    }

    /**
     * Spring Boot 4 stellt nur noch einen Jackson-3-Mapper (tools.jackson) als
     * Auto-Configuration bereit. Die Services (AgentChatService, PipelineService,
     * RagContextBuilder, ...) injizieren aber weiterhin den Jackson-2-Mapper — ohne
     * diesen Bean scheitert der Context-Start mit "No qualifying bean of type
     * com.fasterxml.jackson.databind.ObjectMapper".
     */
    @Bean
    @ConditionalOnMissingBean
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.addMixIn(de.sdlc.contracts.events.Receipt.class, com.actor.work.receipt.ReceiptMixin.class);
        var module = new com.fasterxml.jackson.databind.module.SimpleModule();
        module.addSerializer(de.sdlc.contracts.events.ReceiptStatus.class, new com.fasterxml.jackson.databind.JsonSerializer<>() {
            @Override
            public void serialize(de.sdlc.contracts.events.ReceiptStatus value, com.fasterxml.jackson.core.JsonGenerator gen, com.fasterxml.jackson.databind.SerializerProvider serializers) throws java.io.IOException {
                gen.writeString(value != null ? value.wireValue() : null);
            }
        });
        mapper.registerModule(module);
        return mapper;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(rateLimitInterceptor)
                .addPathPatterns(
                        "/api/v1/tasks/*/agent-message",
                        "/api/v1/tasks/*/run-pipeline",
                        "/api/v1/tasks/*/coder-action",
                        "/api/v1/tasks/*/review-pr"
                );
    }
}