package com.loyaltyhub.rewards.messaging;

import com.loyaltyhub.commons.events.PointsDebitRejected;
import com.loyaltyhub.commons.events.PointsDebited;
import com.loyaltyhub.rewards.redemption.RedemptionService;
import org.springframework.amqp.rabbit.annotation.RabbitHandler;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Uma fila, dois tipos de evento: o header de tipo do JSON decide qual handler é chamado.
 */
@Component
@RabbitListener(queues = RewardsQueues.DEBIT_RESULTS)
class DebitResultListener {

    private final RedemptionService redemptionService;

    DebitResultListener(RedemptionService redemptionService) {
        this.redemptionService = redemptionService;
    }

    @RabbitHandler
    void onDebited(PointsDebited event) {
        redemptionService.onPointsDebited(event);
    }

    @RabbitHandler
    void onRejected(PointsDebitRejected event) {
        redemptionService.onPointsDebitRejected(event);
    }
}
