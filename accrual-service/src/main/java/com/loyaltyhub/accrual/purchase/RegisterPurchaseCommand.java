package com.loyaltyhub.accrual.purchase;

import java.math.BigDecimal;

public record RegisterPurchaseCommand(
        String partnerId,
        String externalId,
        String customerId,
        BigDecimal amount,
        String currency
) {
}
