package com.loyaltyhub.commons.observability;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;

import java.util.HashMap;
import java.util.Map;

/**
 * Leva o contexto de trace de uma thread a outra passando pelo banco.
 *
 * <p>Quem publica o evento é o relay, um processo agendado que não conhece a requisição original.
 * Sem guardar o contexto junto com o evento, o trace terminaria no commit e o consumidor
 * apareceria como uma operação sem relação com a compra ou o resgate que a originou.
 */
public class TraceContext {

    private final Tracer tracer;
    private final Propagator propagator;

    public TraceContext(Tracer tracer, Propagator propagator) {
        this.tracer = tracer;
        this.propagator = propagator;
    }

    /** Usado quando o tracing está desligado: nada é gravado e a ação roda normalmente. */
    public static TraceContext disabled() {
        return new TraceContext(null, null);
    }

    /** Serializa o contexto atual (headers W3C {@code traceparent}/{@code tracestate}). */
    public Map<String, String> capture() {
        Map<String, String> carrier = new HashMap<>();
        Span current = enabled() ? tracer.currentSpan() : null;
        if (current != null) {
            propagator.inject(current.context(), carrier, Map::put);
        }
        return carrier;
    }

    /** Executa a ação dentro de um span filho do contexto capturado. */
    public void resume(Map<String, String> carrier, String spanName, Runnable action) {
        if (!enabled() || carrier == null || carrier.isEmpty()) {
            action.run();
            return;
        }
        Span span = propagator.extract(carrier, Map::get).name(spanName).start();
        try (Tracer.SpanInScope ignored = tracer.withSpan(span)) {
            action.run();
        } catch (RuntimeException e) {
            span.error(e);
            throw e;
        } finally {
            span.end();
        }
    }

    private boolean enabled() {
        return tracer != null && propagator != null;
    }
}
