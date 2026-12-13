package com.loyaltyhub.commons.events;

import java.time.Instant;
import java.util.UUID;

@RoutingKey(LoyaltyTopology.REDEMPTION_REQUESTED)
public record RedemptionRequested(
        UUID eventId,
        Instant occurredAt,
        String redemptionId,
        String customerId,
        String rewardId,
        String rewardName,
        long points
) implements DomainEvent {

    public static RedemptionRequested of(String redemptionId, String customerId, String rewardId,
                                         String rewardName, long points) {
        return new RedemptionRequested(UUID.randomUUID(), Instant.now(), redemptionId, customerId,
                rewardId, rewardName, points);
    }
}
