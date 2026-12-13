package com.loyaltyhub.commons.events;

import java.time.Instant;
import java.util.UUID;

@RoutingKey(LoyaltyTopology.REDEMPTION_CONFIRMED)
public record RedemptionConfirmed(
        UUID eventId,
        Instant occurredAt,
        String redemptionId,
        String customerId,
        String rewardId,
        String rewardName,
        long points
) implements DomainEvent {

    public static RedemptionConfirmed of(String redemptionId, String customerId, String rewardId,
                                         String rewardName, long points) {
        return new RedemptionConfirmed(UUID.randomUUID(), Instant.now(), redemptionId, customerId,
                rewardId, rewardName, points);
    }
}
