package com.loyaltyhub.commons.events;

import java.time.Instant;
import java.util.UUID;

@RoutingKey(LoyaltyTopology.REDEMPTION_REJECTED)
public record RedemptionRejected(
        UUID eventId,
        Instant occurredAt,
        String redemptionId,
        String customerId,
        String rewardId,
        String rewardName,
        String reason
) implements DomainEvent {

    public static RedemptionRejected of(String redemptionId, String customerId, String rewardId,
                                        String rewardName, String reason) {
        return new RedemptionRejected(UUID.randomUUID(), Instant.now(), redemptionId, customerId,
                rewardId, rewardName, reason);
    }
}
