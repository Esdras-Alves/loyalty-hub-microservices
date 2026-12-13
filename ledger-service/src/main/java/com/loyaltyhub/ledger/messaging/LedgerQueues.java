package com.loyaltyhub.ledger.messaging;

import com.loyaltyhub.commons.events.LoyaltyTopology;
import com.loyaltyhub.commons.messaging.QueueBindings;
import org.springframework.amqp.core.Declarables;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class LedgerQueues {

    static final String PURCHASES = "ledger.purchase-registered";
    static final String REDEMPTIONS = "ledger.redemption-requested";

    @Bean
    Declarables ledgerPurchasesQueue() {
        return QueueBindings.durableQueueWithDlq(PURCHASES, LoyaltyTopology.PURCHASE_REGISTERED);
    }

    @Bean
    Declarables ledgerRedemptionsQueue() {
        return QueueBindings.durableQueueWithDlq(REDEMPTIONS, LoyaltyTopology.REDEMPTION_REQUESTED);
    }
}
