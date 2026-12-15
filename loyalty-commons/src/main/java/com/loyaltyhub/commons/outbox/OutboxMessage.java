package com.loyaltyhub.commons.outbox;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Map;

/**
 * Evento gravado na mesma transação da mudança de negócio (Transactional Outbox).
 * O {@link OutboxRelay} publica no RabbitMQ de forma assíncrona.
 */
@Document("outbox")
@CompoundIndex(name = "status_createdAt", def = "{'status': 1, 'createdAt': 1}")
public class OutboxMessage {

    @Id
    private String id;
    private String eventId;
    private String eventType;
    private String routingKey;
    private String payload;
    private String correlationId;
    private Map<String, String> traceContext;
    private OutboxStatus status;
    private int attempts;
    private String lastError;
    private Instant createdAt;

    /** Mensagens já publicadas são removidas automaticamente após 7 dias (índice TTL). */
    @Indexed(expireAfter = "7d")
    private Instant publishedAt;

    protected OutboxMessage() {
    }

    public OutboxMessage(String eventId, String eventType, String routingKey, String payload, String correlationId,
                         Map<String, String> traceContext) {
        this.eventId = eventId;
        this.eventType = eventType;
        this.routingKey = routingKey;
        this.payload = payload;
        this.correlationId = correlationId;
        this.traceContext = traceContext;
        this.status = OutboxStatus.PENDING;
        this.createdAt = Instant.now();
    }

    public void markPublished() {
        this.status = OutboxStatus.PUBLISHED;
        this.publishedAt = Instant.now();
        this.lastError = null;
    }

    public void markAttemptFailed(String error, int maxAttempts) {
        this.attempts++;
        this.lastError = error;
        if (this.attempts >= maxAttempts) {
            this.status = OutboxStatus.FAILED;
        }
    }

    public String getId() { return id; }
    public String getEventId() { return eventId; }
    public String getEventType() { return eventType; }
    public String getRoutingKey() { return routingKey; }
    public String getPayload() { return payload; }
    public String getCorrelationId() { return correlationId; }
    public Map<String, String> getTraceContext() { return traceContext; }
    public OutboxStatus getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public String getLastError() { return lastError; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getPublishedAt() { return publishedAt; }
}
