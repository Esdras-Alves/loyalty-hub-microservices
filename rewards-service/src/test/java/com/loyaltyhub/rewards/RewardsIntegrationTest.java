package com.loyaltyhub.rewards;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.loyaltyhub.commons.events.LoyaltyTopology;
import com.loyaltyhub.commons.events.PointsDebitRejected;
import com.loyaltyhub.commons.events.PointsDebited;
import com.loyaltyhub.rewards.catalog.Reward;
import com.loyaltyhub.rewards.catalog.RewardRepository;
import com.loyaltyhub.rewards.redemption.RedemptionRepository;
import com.loyaltyhub.rewards.redemption.RedemptionStatus;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Saga de resgate com o ledger simulado: a resposta do débito chega pelo RabbitMQ.
 * Requer Docker; é ignorado automaticamente quando o Docker não está disponível.
 */
@SpringBootTest(properties = "loyalty.seed.enabled=false")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class RewardsIntegrationTest {

    @Container
    @ServiceConnection
    static MongoDBContainer mongo = new MongoDBContainer("mongo:7.0");

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:3.13-management-alpine");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private RabbitTemplate rabbitTemplate;
    @Autowired
    private RewardRepository rewards;
    @Autowired
    private RedemptionRepository redemptions;

    @Test
    void confirmsRedemptionWhenPointsAreDebited() throws Exception {
        Reward reward = rewards.save(new Reward("SKU-OK", "Café", "", 150, 5, null));

        String redemptionId = requestRedemption("ana", reward.getId());
        rabbitTemplate.convertAndSend(LoyaltyTopology.EVENTS_EXCHANGE, LoyaltyTopology.POINTS_DEBITED,
                PointsDebited.of(redemptionId, "ana", 150, 850));

        awaitStatus(redemptionId, RedemptionStatus.CONFIRMED);
        assertThat(rewards.findById(reward.getId()).orElseThrow().getStock()).isEqualTo(4);
    }

    @Test
    void rejectsRedemptionAndReturnsStockWhenDebitFails() throws Exception {
        Reward reward = rewards.save(new Reward("SKU-NO", "Fone", "", 4_500, 1, null));

        String redemptionId = requestRedemption("bia", reward.getId());
        assertThat(rewards.findById(reward.getId()).orElseThrow().getStock()).isZero();

        // Com estoque zerado, um segundo resgate é recusado na hora
        mvc.perform(post("/api/v1/redemptions").with(customer("caio")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":\"caio\",\"rewardId\":\"%s\"}".formatted(reward.getId())))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("OUT_OF_STOCK"));

        rabbitTemplate.convertAndSend(LoyaltyTopology.EVENTS_EXCHANGE, LoyaltyTopology.POINTS_DEBIT_REJECTED,
                PointsDebitRejected.of(redemptionId, "bia", 4_500, 100, PointsDebitRejected.INSUFFICIENT_BALANCE));

        awaitStatus(redemptionId, RedemptionStatus.REJECTED);
        assertThat(rewards.findById(reward.getId()).orElseThrow().getStock()).isEqualTo(1);
    }

    private String requestRedemption(String customerId, String rewardId) throws Exception {
        String response = mvc.perform(post("/api/v1/redemptions").with(customer(customerId)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":\"%s\",\"rewardId\":\"%s\"}".formatted(customerId, rewardId)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(response);
        return json.get("id").asText();
    }

    private static JwtRequestPostProcessor customer(String username) {
        return jwt().jwt(token -> token.claim("preferred_username", username))
                .authorities(new SimpleGrantedAuthority("ROLE_customer"));
    }

    private void awaitStatus(String redemptionId, RedemptionStatus expected) {
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                assertThat(redemptions.findById(redemptionId).orElseThrow().getStatus()).isEqualTo(expected));
    }
}
