package com.loyaltyhub.commons.inbox;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Padrão "Idempotent Consumer": registra o evento processado na mesma transação
 * da mudança de negócio. Reentregas do RabbitMQ são ignoradas.
 */
public class IdempotencyGuard {

    private final MongoTemplate mongoTemplate;

    public IdempotencyGuard(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * @return {@code true} se é a primeira vez que o consumidor processa o evento.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean firstTime(String consumer, UUID eventId) {
        String key = consumer + ":" + eventId;
        if (mongoTemplate.exists(new Query(Criteria.where("_id").is(key)), ProcessedEvent.class)) {
            return false;
        }
        // Em caso de corrida, o insert falha por chave duplicada, a transação é desfeita
        // e o retry do listener cai no "exists" acima.
        mongoTemplate.insert(new ProcessedEvent(key));
        return true;
    }
}
