package com.loyaltyhub.commons.events;

import java.time.Instant;
import java.util.UUID;

@RoutingKey(LoyaltyTopology.POINTS_DEBITED)
public record PointsDebited(
        UUID eventId,
        Instant occurredAt,
        String redemptionId,
        String customerId,
        long points,
        long balance
) implements DomainEvent {

    public static PointsDebited of(String redemptionId, String customerId, long points, long balance) {
        return new PointsDebited(UUID.randomUUID(), Instant.now(), redemptionId, customerId, points, balance);
    }
}
