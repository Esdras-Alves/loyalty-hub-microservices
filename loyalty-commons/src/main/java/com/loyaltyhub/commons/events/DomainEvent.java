package com.loyaltyhub.commons.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Contrato base de todo evento de domínio trafegado no RabbitMQ.
 * O {@code eventId} é usado como chave de idempotência pelos consumidores.
 */
public interface DomainEvent {

    UUID eventId();

    Instant occurredAt();
}
