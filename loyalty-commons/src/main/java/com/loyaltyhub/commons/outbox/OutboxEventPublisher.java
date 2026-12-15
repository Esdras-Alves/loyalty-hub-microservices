package com.loyaltyhub.commons.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.loyaltyhub.commons.events.DomainEvent;
import com.loyaltyhub.commons.events.RoutingKey;
import com.loyaltyhub.commons.messaging.CorrelationId;
import com.loyaltyhub.commons.observability.TraceContext;
import org.slf4j.MDC;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ponto único para os serviços publicarem eventos. Exige uma transação ativa
 * para garantir que o evento só existe se a mudança de negócio for confirmada.
 */
public class OutboxEventPublisher {

    private final MongoTemplate mongoTemplate;
    private final ObjectMapper objectMapper;
    private final TraceContext traceContext;

    public OutboxEventPublisher(MongoTemplate mongoTemplate, ObjectMapper objectMapper, TraceContext traceContext) {
        this.mongoTemplate = mongoTemplate;
        this.objectMapper = objectMapper;
        this.traceContext = traceContext;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(DomainEvent event) {
        OutboxMessage message = new OutboxMessage(
                event.eventId().toString(),
                event.getClass().getName(),
                routingKeyOf(event),
                toJson(event),
                MDC.get(CorrelationId.MDC_KEY),
                traceContext.capture());
        mongoTemplate.insert(message);
    }

    static String routingKeyOf(DomainEvent event) {
        RoutingKey routingKey = event.getClass().getAnnotation(RoutingKey.class);
        if (routingKey == null) {
            throw new IllegalArgumentException(
                    "Evento %s não possui @RoutingKey".formatted(event.getClass().getSimpleName()));
        }
        return routingKey.value();
    }

    private String toJson(DomainEvent event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Falha ao serializar evento " + event.eventId(), e);
        }
    }
}
