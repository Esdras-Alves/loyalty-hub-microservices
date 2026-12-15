package com.loyaltyhub.gateway;

import io.micrometer.common.KeyValue;
import io.micrometer.common.KeyValues;
import io.micrometer.observation.ObservationPredicate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.reactive.observation.DefaultServerRequestObservationConvention;
import org.springframework.http.server.reactive.observation.ServerRequestObservationContext;
import org.springframework.http.server.reactive.observation.ServerRequestObservationConvention;

/** Mesmas regras dos microsserviços (loyalty-commons), na versão reativa. */
@Configuration(proxyBeanMethods = false)
class ObservabilityConfig {

    @Bean
    ObservationPredicate ignoreActuatorRequests() {
        return (name, context) -> !(context instanceof ServerRequestObservationContext request
                && request.getCarrier().getPath().value().startsWith("/actuator"));
    }

    /** O header de resposta é usado porque o gateway gera o id quando o cliente não o envia. */
    @Bean
    ServerRequestObservationConvention correlatedRequestConvention() {
        return new DefaultServerRequestObservationConvention() {
            @Override
            public KeyValues getHighCardinalityKeyValues(ServerRequestObservationContext context) {
                KeyValues defaults = super.getHighCardinalityKeyValues(context);
                String correlationId = context.getResponse() == null ? null
                        : context.getResponse().getHeaders().getFirst(CorrelationIdGlobalFilter.HEADER);
                return correlationId == null ? defaults
                        : defaults.and(KeyValue.of("correlation.id", correlationId));
            }
        };
    }
}
