package com.actor.llm;

import com.actor.shared.config.AnthropicConfig;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import okhttp3.Request;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Header, die company-mcp auf {@code /llm/v1/*} erwartet.
 * Die Basis-URL bleibt {@code actor.llm.openai-base-url} und endet beim Gateway auf {@code /llm}.
 */
public final class GatewayCallHeaders {

    public static final String HEADER_TOKEN = "X-Company-Mcp-Token";
    public static final String HEADER_TENANT = "X-SDLC-Tenant-Id";
    public static final String HEADER_DATA_CLASS = "X-SDLC-Data-Class";
    public static final String HEADER_SOURCE = "X-SDLC-Source";
    public static final String HEADER_TRACEPARENT = "traceparent";

    private static final Set<String> DATA_CLASSES = Set.of(
            "oeffentlich", "intern", "vertraulich", "personenbezogen");

    private GatewayCallHeaders() {
    }

    public static void apply(Request.Builder builder, AnthropicConfig config, Tracer tracer) {
        builder.addHeader(HEADER_DATA_CLASS, dataClass(config));
        builder.addHeader(HEADER_SOURCE, "actor");
        builder.addHeader(HEADER_TRACEPARENT, traceparent(tracer));
        if (!config.isGateway()) {
            return;
        }
        builder.addHeader(HEADER_TOKEN, config.getGatewayToken().trim());
        builder.addHeader(HEADER_TENANT, tenant(config));
    }

    public static String chatModel(AnthropicConfig config, String requested) {
        if (config.isGateway()) {
            if (requested != null && !requested.isBlank()
                    && requested.indexOf('/') < 0 && requested.indexOf(':') < 0) {
                return requested.trim();
            }
            String alias = config.getGatewayAlias();
            return alias == null || alias.isBlank() ? "standard" : alias.trim();
        }
        return requested != null && !requested.isBlank() ? requested : config.getDefaultModel();
    }

    public static String embeddingModel(AnthropicConfig config) {
        if (config.isGateway()) {
            return "embedding";
        }
        return config.getEmbeddingModel();
    }

    private static String dataClass(AnthropicConfig config) {
        String value = config.getDataClass();
        if (value == null || value.isBlank()) {
            return "vertraulich";
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (!DATA_CLASSES.contains(normalized)) {
            throw new IllegalStateException(
                    "ACTOR_AI_DATA_CLASS muss oeffentlich, intern, vertraulich oder personenbezogen sein.");
        }
        return normalized;
    }

    private static String tenant(AnthropicConfig config) {
        String tenant = config.getGatewayTenantId();
        if (tenant == null || tenant.isBlank()) {
            throw new IllegalStateException("ACTOR_AI_GATEWAY_TENANT_ID fehlt.");
        }
        try {
            return UUID.fromString(tenant.trim()).toString();
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("ACTOR_AI_GATEWAY_TENANT_ID muss eine UUID sein.");
        }
    }

    private static String traceparent(Tracer tracer) {
        Span span = tracer == null ? null : tracer.currentSpan();
        if (span != null && span.context() != null) {
            String traceId = span.context().traceId();
            String spanId = span.context().spanId();
            if (traceId != null && traceId.matches("[0-9a-f]{32}")
                    && spanId != null && spanId.matches("[0-9a-f]{16}")) {
                return "00-" + traceId + "-" + spanId + "-01";
            }
        }
        String random = UUID.randomUUID().toString().replace("-", "");
        String spanId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        return "00-" + random + "-" + spanId + "-01";
    }
}
