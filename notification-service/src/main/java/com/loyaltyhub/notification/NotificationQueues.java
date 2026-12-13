package com.loyaltyhub.notification;

import com.loyaltyhub.commons.events.LoyaltyTopology;
import com.loyaltyhub.commons.messaging.QueueBindings;
import org.springframework.amqp.core.Declarables;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class NotificationQueues {

    @Bean
    Declarables notificationQueue() {
        return QueueBindings.durableQueueWithDlq(NotificationListener.QUEUE,
                LoyaltyTopology.POINTS_CREDITED,
                LoyaltyTopology.POINTS_EXPIRED,
                LoyaltyTopology.REDEMPTION_CONFIRMED,
                LoyaltyTopology.REDEMPTION_REJECTED);
    }
}
