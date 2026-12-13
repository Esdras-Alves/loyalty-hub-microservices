package com.loyaltyhub.commons.events;

import java.time.Instant;
import java.util.UUID;

@RoutingKey(LoyaltyTopology.POINTS_DEBIT_REJECTED)
public record PointsDebitRejected(
        UUID eventId,
        Instant occurredAt,
        String redemptionId,
        String customerId,
        long requestedPoints,
        long availableBalance,
        String reason
) implements DomainEvent {

    public static final String INSUFFICIENT_BALANCE = "INSUFFICIENT_BALANCE";

    public static PointsDebitRejected of(String redemptionId, String customerId, long requestedPoints,
                                         long availableBalance, String reason) {
        return new PointsDebitRejected(UUID.randomUUID(), Instant.now(), redemptionId, customerId,
                requestedPoints, availableBalance, reason);
    }
}
