package com.actor.work.receipt;

import de.sdlc.contracts.events.Receipt;
import de.sdlc.contracts.factoryspec.FactorySpecException;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;

@Service
public class ReceiptService {

    private static final Logger log = LoggerFactory.getLogger(ReceiptService.class);
    public static final String RECEIVER_NAME = "actor";
    /** Header für `trace_id` aus dem Ereignis-Umschlag, wenn kein `traceparent` kommt (WS-02 T8). */
    public static final String TRACE_ID_HEADER = "X-SDLC-Trace-Id";
    private static final Pattern TRACE_ID = Pattern.compile("[0-9a-f]{32}");
    /** Synthetischer Remote-Parent, wenn nur die Trace-ID aus dem Umschlag bekannt ist. */
    private static final String EVENT_PARENT_SPAN = "0000000000000001";

    private final ReceivedEventRepository repository;
    private final Tracer tracer;

    @Autowired
    public ReceiptService(ReceivedEventRepository repository, ObjectProvider<Tracer> tracerProvider) {
        this.repository = repository;
        this.tracer = tracerProvider.getIfAvailable();
    }

    /** Für Unit-Tests ohne Tracing. */
    public ReceiptService(ReceivedEventRepository repository) {
        this.repository = repository;
        this.tracer = null;
    }

    @Transactional
    public <T> Received<T> receive(UUID eventId, String endpoint, Supplier<T> action) {
        return receive(eventId, endpoint, null, false, action);
    }

    /**
     * Empfängt ein Ereignis. Ohne HTTP-{@code traceparent} und mit gültiger {@code eventTraceId}
     * (32 Hex-Kleinbuchstaben aus dem Umschlag) läuft die Aktion unter genau dieser Trace-ID.
     */
    @Transactional
    public <T> Received<T> receive(
            UUID eventId,
            String endpoint,
            String eventTraceId,
            boolean hasTraceparent,
            Supplier<T> action
    ) {
        if (hasTraceparent || tracer == null || !isSafeTraceId(eventTraceId)) {
            return doReceive(eventId, endpoint, action);
        }
        TraceContext parent = tracer.traceContextBuilder()
                .traceId(eventTraceId)
                .spanId(EVENT_PARENT_SPAN)
                .sampled(true)
                .build();
        Span span = tracer.spanBuilder()
                .setParent(parent)
                .name("sdlc.receipt.receive")
                .start();
        try (Tracer.SpanInScope ignored = tracer.withSpan(span)) {
            return doReceive(eventId, endpoint, action);
        } finally {
            span.end();
        }
    }

    private <T> Received<T> doReceive(UUID eventId, String endpoint, Supplier<T> action) {
        if (eventId == null) {
            log.warn("X-SDLC-Event-Id fehlt für Endpoint {}", endpoint);
            return new Received<>(null, action.get());
        }

        Optional<ReceivedEvent> existing = repository.findById(eventId);
        if (existing.isPresent()) {
            ReceivedEvent ev = existing.get();
            if ("rejected".equalsIgnoreCase(ev.getStatus())) {
                Receipt receipt = Receipt.rejected(eventId, RECEIVER_NAME, ev.getReason(), ev.getReceivedAt());
                throw new RejectedReceiptException(receipt, ev.getReason(), "Bereits als abgelehnt erfasst: " + ev.getReason());
            }
            Receipt duplicateReceipt = Receipt.duplicate(eventId, RECEIVER_NAME, Instant.now());
            return new Received<>(duplicateReceipt, null);
        }

        Instant now = Instant.now();
        try {
            T result = action.get();
            repository.save(new ReceivedEvent(eventId, endpoint, "accepted", null, now));
            Receipt accepted = Receipt.accepted(eventId, RECEIVER_NAME, now);
            return new Received<>(accepted, result);
        } catch (FactorySpecException ex) {
            String code = ex.code().name();
            repository.save(new ReceivedEvent(eventId, endpoint, "rejected", code, now));
            Receipt rejected = Receipt.rejected(eventId, RECEIVER_NAME, code, now);
            throw new RejectedReceiptException(rejected, code, ex.getMessage());
        }
    }

    static boolean isSafeTraceId(String value) {
        return value != null && TRACE_ID.matcher(value).matches();
    }
}
