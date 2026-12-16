package com.loyaltyhub.commons.observability;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.otel.bridge.OtelCurrentTraceContext;
import io.micrometer.tracing.otel.bridge.OtelPropagator;
import io.micrometer.tracing.otel.bridge.OtelTracer;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.propagation.ContextPropagators;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import io.opentelemetry.sdk.trace.export.SpanExporter;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TraceContextTest {

    // Sem nenhum processador, o SDK devolve um tracer inerte, que não cria spans
    private final io.opentelemetry.api.trace.Tracer otel = SdkTracerProvider.builder()
            .addSpanProcessor(SimpleSpanProcessor.create(SpanExporter.composite()))
            .build().get("test");
    private final Tracer tracer = new OtelTracer(otel, new OtelCurrentTraceContext(), event -> { });
    private final TraceContext traceContext = new TraceContext(tracer,
            new OtelPropagator(ContextPropagators.create(W3CTraceContextPropagator.getInstance()), otel));

    @Test
    void resumesTheOriginalTraceAfterTheRequestHasEnded() {
        Span request = tracer.nextSpan().name("POST /purchases").start();
        Map<String, String> stored;
        try (Tracer.SpanInScope ignored = tracer.withSpan(request)) {
            stored = traceContext.capture();
        }
        request.end();
        assertThat(stored).containsKey("traceparent");
        assertThat(tracer.currentSpan()).isNull();

        AtomicReference<Span> duringRelay = new AtomicReference<>();
        traceContext.resume(stored, "outbox publish", () -> duringRelay.set(tracer.currentSpan()));

        assertThat(duringRelay.get().context().traceId()).isEqualTo(request.context().traceId());
        assertThat(duringRelay.get().context().parentId()).isEqualTo(request.context().spanId());
        assertThat(tracer.currentSpan()).isNull();
    }

    @Test
    void runsTheActionWithoutStoredContext() {
        AtomicBoolean executed = new AtomicBoolean();
        // null: mensagens gravadas antes desta versão não têm o campo
        traceContext.resume(null, "outbox publish", () -> executed.set(true));
        assertThat(executed).isTrue();
    }

    @Test
    void propagatesFailuresSoTheRelayCanRetry() {
        assertThatThrownBy(() -> traceContext.resume(
                Map.of("traceparent", "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01"), "outbox publish",
                () -> { throw new IllegalStateException("broker fora"); }))
                .hasMessage("broker fora");
        assertThat(tracer.currentSpan()).isNull();
    }

    @Test
    void capturesNothingWhenTracingIsDisabled() {
        assertThat(TraceContext.disabled().capture()).isEmpty();
    }
}
