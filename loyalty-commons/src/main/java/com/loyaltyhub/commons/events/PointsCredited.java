package com.loyaltyhub.commons.events;

import java.time.Instant;
import java.util.UUID;

@RoutingKey(LoyaltyTopology.POINTS_CREDITED)
public record PointsCredited(
        UUID eventId,
        Instant occurredAt,
        String customerId,
        String entryId,
        String purchaseId,
        long points,
        long balance,
        Instant expiresAt
) implements DomainEvent {

    public static PointsCredited of(String customerId, String entryId, String purchaseId,
                                    long points, long balance, Instant expiresAt) {
        return new PointsCredited(UUID.randomUUID(), Instant.now(), customerId, entryId, purchaseId,
                points, balance, expiresAt);
    }
}
