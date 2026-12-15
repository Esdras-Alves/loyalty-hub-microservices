package com.loyaltyhub.commons.outbox;

import com.loyaltyhub.commons.events.LoyaltyTopology;
import com.loyaltyhub.commons.messaging.CorrelationId;
import com.loyaltyhub.commons.observability.TraceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.scheduling.annotation.Scheduled;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Lê mensagens pendentes do outbox e publica no RabbitMQ aguardando o publisher confirm.
 * Garante entrega "at-least-once": os consumidores precisam ser idempotentes.
 */
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final String TYPE_ID_HEADER = "__TypeId__";
    private static final long CONFIRM_TIMEOUT_MS = 5_000;

    private final MongoTemplate mongoTemplate;
    private final RabbitTemplate rabbitTemplate;
    private final TraceContext traceContext;
    private final int batchSize;
    private final int maxAttempts;

    public OutboxRelay(MongoTemplate mongoTemplate, RabbitTemplate rabbitTemplate, TraceContext traceContext,
                       int batchSize, int maxAttempts) {
        this.mongoTemplate = mongoTemplate;
        this.rabbitTemplate = rabbitTemplate;
        this.traceContext = traceContext;
        this.batchSize = batchSize;
        this.maxAttempts = maxAttempts;
    }

    @Scheduled(fixedDelayString = "${loyalty.outbox.poll-interval-ms:500}")
    public void publishPending() {
        Query query = new Query(Criteria.where("status").is(OutboxStatus.PENDING))
                .with(Sort.by(Sort.Direction.ASC, "createdAt"))
                .limit(batchSize);
        List<OutboxMessage> pending = mongoTemplate.find(query, OutboxMessage.class);

        for (OutboxMessage message : pending) {
            try {
                traceContext.resume(message.getTraceContext(), "outbox publish", () -> send(message));
                message.markPublished();
                mongoTemplate.save(message);
            } catch (Exception e) {
                message.markAttemptFailed(e.getMessage(), maxAttempts);
                mongoTemplate.save(message);
                log.warn("Falha ao publicar evento {} ({}), tentativa {}/{}: {}", message.getEventId(),
                        message.getRoutingKey(), message.getAttempts(), maxAttempts, e.getMessage());
                // Interrompe o lote para preservar a ordem e não insistir com o broker indisponível.
                return;
            }
        }
    }

    private void send(OutboxMessage outboxMessage) {
        MessageProperties properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setContentEncoding(StandardCharsets.UTF_8.name());
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        properties.setMessageId(outboxMessage.getEventId());
        properties.setHeader(TYPE_ID_HEADER, outboxMessage.getEventType());
        if (outboxMessage.getCorrelationId() != null) {
            properties.setHeader(CorrelationId.MESSAGE_HEADER, outboxMessage.getCorrelationId());
        }
        Message amqpMessage = new Message(outboxMessage.getPayload().getBytes(StandardCharsets.UTF_8), properties);

        rabbitTemplate.invoke(operations -> {
            operations.send(LoyaltyTopology.EVENTS_EXCHANGE, outboxMessage.getRoutingKey(), amqpMessage);
            operations.waitForConfirmsOrDie(CONFIRM_TIMEOUT_MS);
            return null;
        });
    }
}
