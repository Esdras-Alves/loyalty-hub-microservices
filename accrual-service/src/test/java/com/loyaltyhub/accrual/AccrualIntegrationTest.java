package com.loyaltyhub.accrual;

import com.loyaltyhub.commons.events.LoyaltyTopology;
import com.loyaltyhub.commons.events.PurchaseRegistered;
import com.loyaltyhub.commons.outbox.OutboxMessage;
import com.loyaltyhub.commons.outbox.OutboxStatus;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Fluxo real: HTTP -> MongoDB (transação + outbox) -> RabbitMQ.
 * Requer Docker; é ignorado automaticamente quando o Docker não está disponível.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class AccrualIntegrationTest {

    @Container
    @ServiceConnection
    static MongoDBContainer mongo = new MongoDBContainer("mongo:7.0").withReplicaSet();

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:3.13-management-alpine");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private MongoTemplate mongoTemplate;
    @Autowired
    private RabbitTemplate rabbitTemplate;
    @Autowired
    private AmqpAdmin amqpAdmin;
    @Autowired
    private TopicExchange loyaltyEventsExchange;

    @Test
    void registeredPurchaseIsPublishedOnceEvenWhenPartnerRetries() throws Exception {
        // Sem auto-delete: receive() com timeout cria e cancela um consumidor temporário,
        // o que apagaria uma fila auto-delete. O container é descartado no fim do teste.
        Queue probe = new Queue("test.probe." + UUID.randomUUID(), false, false, false);
        amqpAdmin.declareQueue(probe);
        amqpAdmin.declareBinding(BindingBuilder.bind(probe).to(loyaltyEventsExchange)
                .with(LoyaltyTopology.PURCHASE_REGISTERED));

        String body = """
                {"partnerId":"sky-airlines","externalId":"order-42","customerId":"ana","amount":120.50,"currency":"BRL"}
                """;

        mvc.perform(post("/api/v1/purchases").with(jwt().jwt(token -> token.claim("partner_id", "sky-airlines"))
                        .authorities(new SimpleGrantedAuthority("ROLE_partner")))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.points").value(241));
        mvc.perform(post("/api/v1/purchases").with(jwt().jwt(token -> token.claim("partner_id", "sky-airlines"))
                        .authorities(new SimpleGrantedAuthority("ROLE_partner")))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                assertThat(mongoTemplate.findAll(OutboxMessage.class))
                        .singleElement()
                        .extracting(OutboxMessage::getStatus).isEqualTo(OutboxStatus.PUBLISHED));

        Object received = rabbitTemplate.receiveAndConvert(probe.getName(), 5_000);
        assertThat(received).isInstanceOfSatisfying(PurchaseRegistered.class, event -> {
            assertThat(event.customerId()).isEqualTo("ana");
            assertThat(event.points()).isEqualTo(241);
        });
        assertThat(rabbitTemplate.receive(probe.getName(), 500)).isNull();
    }
}
