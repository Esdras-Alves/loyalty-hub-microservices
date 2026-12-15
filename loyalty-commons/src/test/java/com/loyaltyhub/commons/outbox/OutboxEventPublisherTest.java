package com.loyaltyhub.commons.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.loyaltyhub.commons.events.DomainEvent;
import com.loyaltyhub.commons.events.LoyaltyTopology;
import com.loyaltyhub.commons.events.PurchaseRegistered;
import com.loyaltyhub.commons.messaging.CorrelationId;
import com.loyaltyhub.commons.observability.TraceContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.MDC;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class OutboxEventPublisherTest {

    private final MongoTemplate mongoTemplate = mock(MongoTemplate.class);
    private final ObjectMapper objectMapper = JsonMapper.builder().findAndAddModules().build();
    private final OutboxEventPublisher publisher =
            new OutboxEventPublisher(mongoTemplate, objectMapper, TraceContext.disabled());

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void storesEventWithRoutingKeyTypeAndCorrelationId() {
        MDC.put(CorrelationId.MDC_KEY, "corr-123");
        PurchaseRegistered event = PurchaseRegistered.of("p-1", "partner", "customer",
                new BigDecimal("10.50"), "BRL", 21);

        publisher.publish(event);

        ArgumentCaptor<OutboxMessage> captor = ArgumentCaptor.forClass(OutboxMessage.class);
        verify(mongoTemplate).insert(captor.capture());
        OutboxMessage stored = captor.getValue();
        assertThat(stored.getRoutingKey()).isEqualTo(LoyaltyTopology.PURCHASE_REGISTERED);
        assertThat(stored.getEventType()).isEqualTo(PurchaseRegistered.class.getName());
        assertThat(stored.getEventId()).isEqualTo(event.eventId().toString());
        assertThat(stored.getCorrelationId()).isEqualTo("corr-123");
        assertThat(stored.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(stored.getPayload()).contains("\"purchaseId\":\"p-1\"").contains("\"points\":21");
    }

    @Test
    void rejectsEventWithoutRoutingKey() {
        DomainEvent unannotated = new DomainEvent() {
            @Override
            public UUID eventId() { return UUID.randomUUID(); }

            @Override
            public Instant occurredAt() { return Instant.now(); }
        };

        assertThatThrownBy(() -> publisher.publish(unannotated))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("@RoutingKey");
    }

    @Test
    void failedAttemptsEventuallyMarkMessageAsFailed() {
        OutboxMessage message = new OutboxMessage("id", "type", "rk", "{}", null, null);

        message.markAttemptFailed("broker down", 2);
        assertThat(message.getStatus()).isEqualTo(OutboxStatus.PENDING);

        message.markAttemptFailed("broker down", 2);
        assertThat(message.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(message.getAttempts()).isEqualTo(2);
    }
}
