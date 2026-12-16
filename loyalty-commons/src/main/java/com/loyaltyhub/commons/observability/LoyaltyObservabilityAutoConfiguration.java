package com.loyaltyhub.commons.observability;

import com.loyaltyhub.commons.messaging.CorrelationId;
import io.micrometer.common.KeyValue;
import io.micrometer.common.KeyValues;
import io.micrometer.observation.ObservationPredicate;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.data.mongodb.autoconfigure.DataMongoAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.server.observation.DefaultServerRequestObservationConvention;
import org.springframework.http.server.observation.ServerRequestObservationContext;
import org.springframework.http.server.observation.ServerRequestObservationConvention;

/** Traces (OpenTelemetry) e métricas comuns a todos os microsserviços. */
@AutoConfiguration(after = DataMongoAutoConfiguration.class)
public class LoyaltyObservabilityAutoConfiguration {

    @Bean
    TraceContext traceContext(ObjectProvider<Tracer> tracer, ObjectProvider<Propagator> propagator) {
        return new TraceContext(tracer.getIfAvailable(), propagator.getIfAvailable());
    }

    @Bean
    @ConditionalOnBean(MongoTemplate.class)
    @ConditionalOnProperty(name = "loyalty.outbox.relay-enabled", havingValue = "true", matchIfMissing = true)
    OutboxMetrics outboxMetrics(MongoTemplate mongoTemplate) {
        return new OutboxMetrics(mongoTemplate);
    }

    /** Health checks e coletas do Prometheus não viram trace: seriam a maior parte do volume. */
    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    ObservationPredicate ignoreActuatorRequests() {
        return (name, context) -> !(context instanceof ServerRequestObservationContext request
                && request.getCarrier().getRequestURI().startsWith("/actuator"));
    }

    /** Põe o correlation id no span: o código que o cliente informa ao suporte encontra o trace. */
    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    ServerRequestObservationConvention correlatedRequestConvention() {
        return new DefaultServerRequestObservationConvention() {
            @Override
            public KeyValues getHighCardinalityKeyValues(ServerRequestObservationContext context) {
                String correlationId = context.getCarrier().getHeader(CorrelationId.HTTP_HEADER);
                KeyValues defaults = super.getHighCardinalityKeyValues(context);
                return correlationId == null ? defaults
                        : defaults.and(KeyValue.of("correlation.id", correlationId));
            }
        };
    }
}
