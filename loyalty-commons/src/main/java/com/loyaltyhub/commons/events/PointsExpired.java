package com.loyaltyhub.commons.events;

import java.time.Instant;
import java.util.UUID;

@RoutingKey(LoyaltyTopology.POINTS_EXPIRED)
public record PointsExpired(
        UUID eventId,
        Instant occurredAt,
        String customerId,
        String creditEntryId,
        long points,
        long balance
) implements DomainEvent {

    public static PointsExpired of(String customerId, String creditEntryId, long points, long balance) {
        return new PointsExpired(UUID.randomUUID(), Instant.now(), customerId, creditEntryId, points, balance);
    }
}
