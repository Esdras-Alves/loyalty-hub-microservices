package com.loyaltyhub.rewards.redemption;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Estado do saga de resgate. Transições permitidas: PENDING -> CONFIRMED | REJECTED.
 */
@Document("redemptions")
@CompoundIndex(name = "customer_createdAt", def = "{'customerId': 1, 'createdAt': -1}")
public class Redemption {

    @Id
    private String id;
    private String customerId;
    private String rewardId;
    private String rewardName;
    private long points;
    private RedemptionStatus status;
    private String rejectionReason;
    @Version
    private Long version;
    private Instant createdAt;
    private Instant updatedAt;

    protected Redemption() {
    }

    public Redemption(String customerId, String rewardId, String rewardName, long points) {
        this.customerId = customerId;
        this.rewardId = rewardId;
        this.rewardName = rewardName;
        this.points = points;
        this.status = RedemptionStatus.PENDING;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public void confirm() {
        requirePending();
        this.status = RedemptionStatus.CONFIRMED;
        this.updatedAt = Instant.now();
    }

    public void reject(String reason) {
        requirePending();
        this.status = RedemptionStatus.REJECTED;
        this.rejectionReason = reason;
        this.updatedAt = Instant.now();
    }

    public boolean isPending() {
        return status == RedemptionStatus.PENDING;
    }

    private void requirePending() {
        if (!isPending()) {
            throw new IllegalStateException("Resgate %s já finalizado como %s".formatted(id, status));
        }
    }

    public String getId() { return id; }
    public String getCustomerId() { return customerId; }
    public String getRewardId() { return rewardId; }
    public String getRewardName() { return rewardName; }
    public long getPoints() { return points; }
    public RedemptionStatus getStatus() { return status; }
    public String getRejectionReason() { return rejectionReason; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
