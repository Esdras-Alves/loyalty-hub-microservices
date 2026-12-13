package com.loyaltyhub.rewards.redemption;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RedemptionTest {

    @Test
    void startsPendingAndCanBeConfirmed() {
        Redemption redemption = new Redemption("ana", "reward-1", "Café", 150);

        assertThat(redemption.getStatus()).isEqualTo(RedemptionStatus.PENDING);
        redemption.confirm();
        assertThat(redemption.getStatus()).isEqualTo(RedemptionStatus.CONFIRMED);
    }

    @Test
    void rejectionKeepsReason() {
        Redemption redemption = new Redemption("ana", "reward-1", "Café", 150);

        redemption.reject("INSUFFICIENT_BALANCE");

        assertThat(redemption.getStatus()).isEqualTo(RedemptionStatus.REJECTED);
        assertThat(redemption.getRejectionReason()).isEqualTo("INSUFFICIENT_BALANCE");
    }

    @Test
    void finishedRedemptionCannotChangeAgain() {
        Redemption redemption = new Redemption("ana", "reward-1", "Café", 150);
        redemption.confirm();

        assertThatThrownBy(() -> redemption.reject("x")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(redemption::confirm).isInstanceOf(IllegalStateException.class);
    }
}
