package com.loyaltyhub.rewards.redemption;

import com.loyaltyhub.commons.events.PointsDebitRejected;
import com.loyaltyhub.commons.events.PointsDebited;
import com.loyaltyhub.commons.events.RedemptionConfirmed;
import com.loyaltyhub.commons.events.RedemptionRejected;
import com.loyaltyhub.commons.events.RedemptionRequested;
import com.loyaltyhub.commons.inbox.IdempotencyGuard;
import com.loyaltyhub.commons.outbox.OutboxEventPublisher;
import com.loyaltyhub.commons.web.BusinessRuleException;
import com.loyaltyhub.rewards.catalog.Reward;
import com.loyaltyhub.rewards.catalog.RewardStock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedemptionServiceTest {

    private final RedemptionRepository redemptions = mock(RedemptionRepository.class);
    private final RewardStock stock = mock(RewardStock.class);
    private final IdempotencyGuard idempotency = mock(IdempotencyGuard.class);
    private final OutboxEventPublisher events = mock(OutboxEventPublisher.class);
    private final RedemptionService service = new RedemptionService(redemptions, stock, idempotency, events);

    @BeforeEach
    void setUp() {
        when(idempotency.firstTime(any(), any())).thenReturn(true);
        when(redemptions.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void requestReservesStockAndEmitsEvent() {
        when(stock.reserve("reward-1")).thenReturn(new Reward("SKU", "Café", "", 150, 9, null));

        Redemption redemption = service.request("ana", "reward-1");

        assertThat(redemption.getStatus()).isEqualTo(RedemptionStatus.PENDING);
        assertThat(redemption.getPoints()).isEqualTo(150);
        verify(events).publish(isA(RedemptionRequested.class));
    }

    @Test
    void requestFailsWhenOutOfStock() {
        when(stock.reserve("reward-1")).thenThrow(new BusinessRuleException("OUT_OF_STOCK", "Esgotado"));

        assertThatThrownBy(() -> service.request("ana", "reward-1")).isInstanceOf(BusinessRuleException.class);
        verify(events, never()).publish(any());
    }

    @Test
    void debitConfirmsRedemption() {
        Redemption redemption = new Redemption("ana", "reward-1", "Café", 150);
        when(redemptions.findById("r-1")).thenReturn(Optional.of(redemption));

        service.onPointsDebited(PointsDebited.of("r-1", "ana", 150, 50));

        assertThat(redemption.getStatus()).isEqualTo(RedemptionStatus.CONFIRMED);
        verify(events).publish(isA(RedemptionConfirmed.class));
        verify(stock, never()).release(any());
    }

    @Test
    void rejectionCompensatesStock() {
        Redemption redemption = new Redemption("ana", "reward-1", "Café", 150);
        when(redemptions.findById("r-1")).thenReturn(Optional.of(redemption));

        service.onPointsDebitRejected(PointsDebitRejected.of("r-1", "ana", 150, 20, "INSUFFICIENT_BALANCE"));

        assertThat(redemption.getStatus()).isEqualTo(RedemptionStatus.REJECTED);
        verify(stock).release("reward-1");
        verify(events).publish(isA(RedemptionRejected.class));
    }

    @Test
    void lateRejectionForFinishedRedemptionIsIgnored() {
        Redemption redemption = new Redemption("ana", "reward-1", "Café", 150);
        redemption.confirm();
        when(redemptions.findById("r-1")).thenReturn(Optional.of(redemption));

        service.onPointsDebitRejected(PointsDebitRejected.of("r-1", "ana", 150, 20, "INSUFFICIENT_BALANCE"));

        assertThat(redemption.getStatus()).isEqualTo(RedemptionStatus.CONFIRMED);
        verify(stock, never()).release(any());
    }
}
