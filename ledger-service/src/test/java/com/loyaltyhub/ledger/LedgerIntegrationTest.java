package com.loyaltyhub.ledger;

import com.loyaltyhub.commons.events.LoyaltyTopology;
import com.loyaltyhub.commons.events.PointsDebitRejected;
import com.loyaltyhub.commons.events.PointsDebited;
import com.loyaltyhub.commons.events.PurchaseRegistered;
import com.loyaltyhub.commons.events.RedemptionRequested;
import com.loyaltyhub.ledger.account.AccountRepository;
import com.loyaltyhub.ledger.entry.LedgerService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Fluxo real: evento no RabbitMQ -> listener -> MongoDB (transação) -> outbox -> RabbitMQ.
 * Requer Docker; é ignorado automaticamente quando o Docker não está disponível.
 */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class LedgerIntegrationTest {

    @Container
    @ServiceConnection
    static MongoDBContainer mongo = new MongoDBContainer("mongo:7.0").withReplicaSet();

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:3.13-management-alpine");

    @Autowired
    private RabbitTemplate rabbitTemplate;
    @Autowired
    private AmqpAdmin amqpAdmin;
    @Autowired
    private TopicExchange loyaltyEventsExchange;
    @Autowired
    private AccountRepository accounts;
    @Autowired
    private LedgerService ledgerService;

    @Test
    void creditsOnceDebitsAndExpiresPoints() {
        // Sem auto-delete: receive() com timeout cria e cancela um consumidor temporário,
        // o que apagaria uma fila auto-delete. O container é descartado no fim do teste.
        Queue probe = new Queue("test.probe." + UUID.randomUUID(), false, false, false);
        amqpAdmin.declareQueue(probe);
        amqpAdmin.declareBinding(BindingBuilder.bind(probe).to(loyaltyEventsExchange).with("points.#"));

        // Crédito entregue duas vezes (simulando reentrega do broker) conta uma vez só
        PurchaseRegistered purchase = PurchaseRegistered.of("p-1", "sky", "bia", new BigDecimal("150"), "BRL", 300);
        rabbitTemplate.convertAndSend(LoyaltyTopology.EVENTS_EXCHANGE, LoyaltyTopology.PURCHASE_REGISTERED, purchase);
        rabbitTemplate.convertAndSend(LoyaltyTopology.EVENTS_EXCHANGE, LoyaltyTopology.PURCHASE_REGISTERED, purchase);
        await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> assertThat(accounts.findById("bia")).hasValueSatisfying(
                        account -> assertThat(account.getBalance()).isEqualTo(300)));

        // Resgate acima do saldo é rejeitado
        rabbitTemplate.convertAndSend(LoyaltyTopology.EVENTS_EXCHANGE, LoyaltyTopology.REDEMPTION_REQUESTED,
                RedemptionRequested.of("r-1", "bia", "reward-1", "Viagem", 5_000));
        assertThat(receive(probe, PointsDebitRejected.class).redemptionId()).isEqualTo("r-1");

        // Resgate dentro do saldo é debitado
        rabbitTemplate.convertAndSend(LoyaltyTopology.EVENTS_EXCHANGE, LoyaltyTopology.REDEMPTION_REQUESTED,
                RedemptionRequested.of("r-2", "bia", "reward-2", "Fone", 120));
        assertThat(receive(probe, PointsDebited.class).balance()).isEqualTo(180);

        // Um ano e um dia depois, o restante expira
        Instant future = Instant.now().plus(Duration.ofDays(366));
        ledgerService.findExpiredLotIds(future, 10).forEach(id -> ledgerService.expireLot(id, future));
        assertThat(accounts.findById("bia")).hasValueSatisfying(account -> assertThat(account.getBalance()).isZero());
    }

    /** Lê eventos da fila de teste até encontrar o tipo esperado (ignora PointsCredited etc.). */
    private <T> T receive(Queue probe, Class<T> type) {
        long deadline = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < deadline) {
            Object message = rabbitTemplate.receiveAndConvert(probe.getName(), 1_000);
            if (type.isInstance(message)) {
                return type.cast(message);
            }
        }
        throw new AssertionError("Evento " + type.getSimpleName() + " não recebido");
    }
}
