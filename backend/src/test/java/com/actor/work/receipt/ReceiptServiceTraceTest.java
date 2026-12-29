package com.actor.work.receipt;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReceiptServiceTraceTest {

    private static final String EVENT_TRACE = "0af7651916cd43dd8448eb211c80319c";

    @Mock ReceivedEventRepository repository;
    @Mock ObjectProvider<Tracer> tracerProvider;
    @Mock Tracer tracer;
    @Mock TraceContext.Builder contextBuilder;
    @Mock TraceContext parentContext;
    @Mock Span.Builder spanBuilder;
    @Mock Span span;
    @Mock Tracer.SpanInScope scope;

    @Test
    void continuesEventTraceIdWhenNoTraceparent() {
        when(tracerProvider.getIfAvailable()).thenReturn(tracer);
        when(tracer.traceContextBuilder()).thenReturn(contextBuilder);
        when(contextBuilder.traceId(EVENT_TRACE)).thenReturn(contextBuilder);
        when(contextBuilder.spanId(any())).thenReturn(contextBuilder);
        when(contextBuilder.sampled(true)).thenReturn(contextBuilder);
        when(contextBuilder.build()).thenReturn(parentContext);
        when(tracer.spanBuilder()).thenReturn(spanBuilder);
        when(spanBuilder.setParent(parentContext)).thenReturn(spanBuilder);
        when(spanBuilder.name("sdlc.receipt.receive")).thenReturn(spanBuilder);
        when(spanBuilder.start()).thenReturn(span);
        when(tracer.withSpan(span)).thenReturn(scope);
        when(repository.findById(any())).thenReturn(Optional.empty());

        ReceiptService service = new ReceiptService(repository, tracerProvider);
        UUID eventId = UUID.fromString("11111111-1111-1111-1111-111111111111");

        var received = service.receive(eventId, "/test", EVENT_TRACE, false, () -> "ok");

        ArgumentCaptor<String> traceIdCap = ArgumentCaptor.forClass(String.class);
        verify(contextBuilder).traceId(traceIdCap.capture());
        assertThat(traceIdCap.getValue()).isEqualTo(EVENT_TRACE);
        verify(spanBuilder).setParent(parentContext);
        verify(span).end();
        assertThat(received.body()).isEqualTo("ok");
    }

    @Test
    void ignoresEventTraceIdWhenTraceparentPresent() {
        when(tracerProvider.getIfAvailable()).thenReturn(tracer);
        when(repository.findById(any())).thenReturn(Optional.empty());

        ReceiptService service = new ReceiptService(repository, tracerProvider);
        UUID eventId = UUID.fromString("22222222-2222-2222-2222-222222222222");

        service.receive(eventId, "/test", EVENT_TRACE, true, () -> "ok");

        verify(tracer, never()).traceContextBuilder();
        verify(tracer, never()).spanBuilder();
    }

    @Test
    void rejectsMalformedEventTraceId() {
        when(tracerProvider.getIfAvailable()).thenReturn(tracer);
        when(repository.findById(any())).thenReturn(Optional.empty());

        ReceiptService service = new ReceiptService(repository, tracerProvider);
        UUID eventId = UUID.fromString("33333333-3333-3333-3333-333333333333");

        service.receive(eventId, "/test", "NOT-A-TRACE", false, () -> "ok");

        verify(tracer, never()).traceContextBuilder();
    }

    @Test
    void isSafeTraceIdRequiresLowercase32Hex() {
        assertThat(ReceiptService.isSafeTraceId(EVENT_TRACE)).isTrue();
        assertThat(ReceiptService.isSafeTraceId("4BF92F3577B34DA6A3CE929D0E0E4736")).isFalse();
        assertThat(ReceiptService.isSafeTraceId("short")).isFalse();
        assertThat(ReceiptService.isSafeTraceId(null)).isFalse();
    }
}
