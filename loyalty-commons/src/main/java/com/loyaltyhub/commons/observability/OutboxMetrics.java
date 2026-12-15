package com.loyaltyhub.commons.observability;

import com.loyaltyhub.commons.outbox.OutboxMessage;
import com.loyaltyhub.commons.outbox.OutboxStatus;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.util.List;

/**
 * Eventos parados no outbox são pontos que o cliente ainda não viu: é o sinal mais direto
 * de que a plataforma está atrasada, mesmo com todos os serviços "UP".
 */
public class OutboxMetrics implements MeterBinder {

    private final MongoTemplate mongoTemplate;

    public OutboxMetrics(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        for (OutboxStatus status : List.of(OutboxStatus.PENDING, OutboxStatus.FAILED)) {
            Query byStatus = new Query(Criteria.where("status").is(status));
            Gauge.builder("loyalty.outbox.messages", mongoTemplate,
                            mongo -> mongo.count(byStatus, OutboxMessage.class))
                    .description("Eventos no outbox ainda não publicados")
                    .tag("status", status.name().toLowerCase())
                    .register(registry);
        }
    }
}
