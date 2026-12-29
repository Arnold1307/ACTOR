package com.actor.shared.config;

import com.actor.AbstractIntegrationTest;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.tracing.BaggageInScope;
import io.micrometer.tracing.Tracer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.client.RestClient;

import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletRequest;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@TestPropertySource(properties = {
        "management.opentelemetry.tracing.export.enabled=false",
        "management.tracing.sampling.probability=1.0",
        // sdlcEvents ist nur UP, wenn der Ereignisempfänger konfiguriert ist; /actuator/health soll hier 2xx liefern.
        "actor.events.url=http://127.0.0.1:9",
        "actor.events.token=test-token-not-real",
        "actor.events.tenant-id=a1a1a1a1-0000-4000-8000-000000000001"
})
@Import(TracingIntegrationTest.TraceProbeConfig.class)
class TracingIntegrationTest extends AbstractIntegrationTest {

    private static final String TRACE_ID = "cccccccccccccccccccccccccccccccc";
    private static final String SPAN_ID = "dddddddddddddddd";

    @Autowired Tracer tracer;
    @Autowired RestClient.Builder restClientBuilder;
    @Autowired AtomicReference<String> capturedTraceId;
    @Autowired AtomicReference<String> capturedSpecRef;

    @Test
    void continuesIncomingTraceparent() {
        capturedTraceId.set(null);
        HttpHeaders headers = new HttpHeaders();
        headers.set("traceparent", "00-" + TRACE_ID + "-" + SPAN_ID + "-01");
        ResponseEntity<String> response = restTemplate.exchange(
                "http://localhost:" + port + "/actuator/health",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class);
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(capturedTraceId.get()).isEqualTo(TRACE_ID);
    }

    @Test
    void mapsBaggageSpecRefToRequestAttribute() {
        capturedSpecRef.set(null);
        HttpHeaders headers = new HttpHeaders();
        headers.set("traceparent", "00-" + TRACE_ID + "-" + SPAN_ID + "-01");
        headers.set("baggage", TracingConfig.BAGGAGE_SPEC_REF + "=actor-demo@2.0.0");
        ResponseEntity<String> response = restTemplate.exchange(
                "http://localhost:" + port + "/api/v1/health/ping",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class);
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(capturedSpecRef.get()).isEqualTo("actor-demo@2.0.0");
    }

    @Test
    void outboundRestClientSendsTraceparent() throws Exception {
        AtomicReference<String> outboundTraceparent = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ping", exchange -> {
            outboundTraceparent.set(exchange.getRequestHeaders().getFirst("traceparent"));
            byte[] body = "ok".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            try (BaggageInScope ignored = tracer.createBaggageInScope(
                    TracingConfig.BAGGAGE_SPEC_REF, "actor-demo@2.0.0")) {
                var span = tracer.nextSpan().name("outbound-test").start();
                try (Tracer.SpanInScope scope = tracer.withSpan(span)) {
                    String expectedTraceId = span.context().traceId();
                    restClientBuilder.build().get()
                            .uri(base + "/ping")
                            .retrieve()
                            .toBodilessEntity();
                    assertThat(outboundTraceparent.get())
                            .isNotBlank()
                            .startsWith("00-" + expectedTraceId + "-");
                } finally {
                    span.end();
                }
            }
        } finally {
            server.stop(0);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TraceProbeConfig {
        @Bean
        AtomicReference<String> capturedTraceId() {
            return new AtomicReference<>();
        }

        @Bean
        AtomicReference<String> capturedSpecRef() {
            return new AtomicReference<>();
        }

        @Bean
        @Order(Ordered.LOWEST_PRECEDENCE)
        Filter traceProbeFilter(Tracer tracer,
                                AtomicReference<String> capturedTraceId,
                                AtomicReference<String> capturedSpecRef) {
            return (request, response, chain) -> {
                chain.doFilter(request, response);
                var span = tracer.currentSpan();
                if (span != null) {
                    capturedTraceId.set(span.context().traceId());
                }
                if (request instanceof HttpServletRequest http) {
                    Object attr = http.getAttribute(TracingConfig.REQUEST_ATTR_SPEC_REF);
                    if (attr instanceof String s) {
                        capturedSpecRef.set(s);
                    }
                }
            };
        }
    }
}
