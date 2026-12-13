package com.loyaltyhub.rewards.messaging;

import com.loyaltyhub.commons.events.LoyaltyTopology;
import com.loyaltyhub.commons.messaging.QueueBindings;
import org.springframework.amqp.core.Declarables;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class RewardsQueues {

    static final String DEBIT_RESULTS = "rewards.points-debit-result";

    @Bean
    Declarables rewardsDebitResultsQueue() {
        return QueueBindings.durableQueueWithDlq(DEBIT_RESULTS,
                LoyaltyTopology.POINTS_DEBITED, LoyaltyTopology.POINTS_DEBIT_REJECTED);
    }
}
