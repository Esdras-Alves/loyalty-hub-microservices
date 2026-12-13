package com.loyaltyhub.ledger.messaging;

import com.loyaltyhub.commons.events.PurchaseRegistered;
import com.loyaltyhub.commons.events.RedemptionRequested;
import com.loyaltyhub.ledger.entry.LedgerService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
class LedgerEventListener {

    private final LedgerService ledgerService;

    LedgerEventListener(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @RabbitListener(queues = LedgerQueues.PURCHASES)
    void onPurchaseRegistered(PurchaseRegistered event) {
        ledgerService.credit(event);
    }

    @RabbitListener(queues = LedgerQueues.REDEMPTIONS)
    void onRedemptionRequested(RedemptionRequested event) {
        ledgerService.debit(event);
    }
}
