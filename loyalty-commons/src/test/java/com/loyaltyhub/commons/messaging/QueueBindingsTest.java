package com.loyaltyhub.commons.messaging;

import com.loyaltyhub.commons.events.LoyaltyTopology;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;

import static org.assertj.core.api.Assertions.assertThat;

class QueueBindingsTest {

    @Test
    void createsQueueWithDeadLetterQueueAndBindings() {
        Declarables declarables = QueueBindings.durableQueueWithDlq("ledger.test",
                LoyaltyTopology.PURCHASE_REGISTERED, LoyaltyTopology.REDEMPTION_REQUESTED);

        var queues = declarables.getDeclarablesByType(Queue.class);
        var bindings = declarables.getDeclarablesByType(Binding.class);

        assertThat(queues).extracting(Queue::getName).containsExactly("ledger.test", "ledger.test.dlq");
        Queue main = queues.get(0);
        assertThat(main.isDurable()).isTrue();
        assertThat(main.getArguments())
                .containsEntry("x-dead-letter-exchange", LoyaltyTopology.DEAD_LETTER_EXCHANGE)
                .containsEntry("x-dead-letter-routing-key", "ledger.test.dlq");

        assertThat(bindings).extracting(Binding::getRoutingKey)
                .containsExactlyInAnyOrder("ledger.test.dlq",
                        LoyaltyTopology.PURCHASE_REGISTERED, LoyaltyTopology.REDEMPTION_REQUESTED);
    }
}
