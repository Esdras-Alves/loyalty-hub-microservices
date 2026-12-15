package com.loyaltyhub.commons.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.loyaltyhub.commons.inbox.IdempotencyGuard;
import com.loyaltyhub.commons.observability.TraceContext;
import com.loyaltyhub.commons.outbox.OutboxEventPublisher;
import com.loyaltyhub.commons.outbox.OutboxRelay;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.data.mongo.MongoDataAutoConfiguration;
import org.springframework.boot.autoconfigure.transaction.TransactionAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.TransactionManager;

/**
 * Transações MongoDB, outbox e idempotência. O {@link AutoConfigurationPackage}
 * faz o Spring Data mapear (e indexar) os documentos deste módulo na inicialização.
 */
@AutoConfiguration(after = {MongoDataAutoConfiguration.class, RabbitAutoConfiguration.class},
        before = TransactionAutoConfiguration.class)
@AutoConfigurationPackage(basePackages = "com.loyaltyhub.commons")
@EnableScheduling
public class LoyaltyPersistenceAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(TransactionManager.class)
    MongoTransactionManager transactionManager(MongoDatabaseFactory databaseFactory) {
        return new MongoTransactionManager(databaseFactory);
    }

    @Bean
    OutboxEventPublisher outboxEventPublisher(MongoTemplate mongoTemplate, ObjectMapper objectMapper,
                                              TraceContext traceContext) {
        return new OutboxEventPublisher(mongoTemplate, objectMapper, traceContext);
    }

    @Bean
    IdempotencyGuard idempotencyGuard(MongoTemplate mongoTemplate) {
        return new IdempotencyGuard(mongoTemplate);
    }

    @Bean
    @ConditionalOnBean(RabbitTemplate.class)
    @ConditionalOnProperty(name = "loyalty.outbox.relay-enabled", havingValue = "true", matchIfMissing = true)
    OutboxRelay outboxRelay(MongoTemplate mongoTemplate, RabbitTemplate rabbitTemplate, TraceContext traceContext,
                            @Value("${loyalty.outbox.batch-size:100}") int batchSize,
                            @Value("${loyalty.outbox.max-attempts:20}") int maxAttempts) {
        return new OutboxRelay(mongoTemplate, rabbitTemplate, traceContext, batchSize, maxAttempts);
    }
}
