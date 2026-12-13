package com.loyaltyhub.commons.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@RoutingKey(LoyaltyTopology.PURCHASE_REGISTERED)
public record PurchaseRegistered(
        UUID eventId,
        Instant occurredAt,
        String purchaseId,
        String partnerId,
        String customerId,
        BigDecimal amount,
        String currency,
        long points
) implements DomainEvent {

    public static PurchaseRegistered of(String purchaseId, String partnerId, String customerId,
                                        BigDecimal amount, String currency, long points) {
        return new PurchaseRegistered(UUID.randomUUID(), Instant.now(), purchaseId, partnerId,
                customerId, amount, currency, points);
    }
}
