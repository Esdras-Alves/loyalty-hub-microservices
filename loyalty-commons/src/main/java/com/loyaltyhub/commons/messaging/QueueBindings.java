package com.loyaltyhub.commons.messaging;

import com.loyaltyhub.commons.events.LoyaltyTopology;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Cria uma fila durável ligada ao exchange de eventos, com dead-letter queue dedicada.
 * Mensagens que esgotam as tentativas de retry vão para {@code <fila>.dlq}.
 */
public final class QueueBindings {

    private QueueBindings() {
    }

    public static Declarables durableQueueWithDlq(String queueName, String... routingKeys) {
        String dlqName = dlqName(queueName);

        Queue queue = QueueBuilder.durable(queueName)
                .deadLetterExchange(LoyaltyTopology.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(dlqName)
                .build();
        Queue dlq = QueueBuilder.durable(dlqName).build();

        List<Declarable> declarables = new ArrayList<>();
        declarables.add(queue);
        declarables.add(dlq);
        declarables.add(new Binding(dlqName, Binding.DestinationType.QUEUE,
                LoyaltyTopology.DEAD_LETTER_EXCHANGE, dlqName, null));
        for (String routingKey : routingKeys) {
            declarables.add(new Binding(queueName, Binding.DestinationType.QUEUE,
                    LoyaltyTopology.EVENTS_EXCHANGE, routingKey, null));
        }
        return new Declarables(declarables);
    }

    public static String dlqName(String queueName) {
        return queueName + ".dlq";
    }
}
