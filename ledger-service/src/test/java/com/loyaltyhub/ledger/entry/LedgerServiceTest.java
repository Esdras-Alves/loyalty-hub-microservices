package com.loyaltyhub.ledger.entry;

import com.loyaltyhub.commons.events.DomainEvent;
import com.loyaltyhub.commons.events.PointsCredited;
import com.loyaltyhub.commons.events.PointsDebitRejected;
import com.loyaltyhub.commons.events.PointsDebited;
import com.loyaltyhub.commons.events.PurchaseRegistered;
import com.loyaltyhub.commons.events.RedemptionRequested;
import com.loyaltyhub.commons.inbox.IdempotencyGuard;
import com.loyaltyhub.commons.outbox.OutboxEventPublisher;
import com.loyaltyhub.ledger.PointsProperties;
import com.loyaltyhub.ledger.account.Account;
import com.loyaltyhub.ledger.account.AccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class LedgerServiceTest {

    private final AccountRepository accounts = mock(AccountRepository.class);
    private final LedgerEntryRepository entries = mock(LedgerEntryRepository.class);
    private final IdempotencyGuard idempotency = mock(IdempotencyGuard.class);
    private final OutboxEventPublisher events = mock(OutboxEventPublisher.class);
    private final LedgerService service = new LedgerService(accounts, entries, idempotency, events,
            new PointsProperties(Duration.ofDays(365)));

    @BeforeEach
    void setUp() {
        when(idempotency.firstTime(any(), any())).thenReturn(true);
        when(entries.save(any(LedgerEntry.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void creditOpensAccountAndSetsExpirationFromEventDate() {
        PurchaseRegistered event = PurchaseRegistered.of("p-1", "sky", "ana", new BigDecimal("100"), "BRL", 200);
        when(accounts.findById("ana")).thenReturn(Optional.empty());

        service.credit(event);

        ArgumentCaptor<Account> account = ArgumentCaptor.forClass(Account.class);
        verify(accounts).save(account.capture());
        assertThat(account.getValue().getBalance()).isEqualTo(200);

        PointsCredited credited = (PointsCredited) captureEvent();
        assertThat(credited.balance()).isEqualTo(200);
        assertThat(credited.expiresAt()).isEqualTo(event.occurredAt().plus(Duration.ofDays(365)));
    }

    @Test
    void duplicatedEventIsIgnored() {
        when(idempotency.firstTime(any(), any())).thenReturn(false);

        service.credit(PurchaseRegistered.of("p-1", "sky", "ana", BigDecimal.TEN, "BRL", 20));

        verifyNoInteractions(accounts, entries, events);
    }

    @Test
    void debitIsRejectedWhenBalanceIsInsufficient() {
        Account account = Account.open("ana");
        account.credit(50);
        when(accounts.findById("ana")).thenReturn(Optional.of(account));

        service.debit(RedemptionRequested.of("r-1", "ana", "reward-1", "Fone", 100));

        PointsDebitRejected rejected = (PointsDebitRejected) captureEvent();
        assertThat(rejected.reason()).isEqualTo(PointsDebitRejected.INSUFFICIENT_BALANCE);
        assertThat(rejected.availableBalance()).isEqualTo(50);
        verify(accounts, never()).save(any());
    }

    @Test
    void debitConsumesLotsAndUpdatesBalance() {
        Account account = Account.open("ana");
        account.credit(300);
        LedgerEntry soon = LedgerEntry.credit("ana", 100, "p-1", Instant.now().plus(Duration.ofDays(5)));
        LedgerEntry later = LedgerEntry.credit("ana", 200, "p-2", Instant.now().plus(Duration.ofDays(90)));
        when(accounts.findById("ana")).thenReturn(Optional.of(account));
        when(entries.findAvailableLots("ana")).thenReturn(List.of(soon, later));

        service.debit(RedemptionRequested.of("r-1", "ana", "reward-1", "Fone", 150));

        assertThat(soon.getRemainingPoints()).isZero();
        assertThat(later.getRemainingPoints()).isEqualTo(150);
        assertThat(account.getBalance()).isEqualTo(150);
        PointsDebited debited = (PointsDebited) captureEvent();
        assertThat(debited.balance()).isEqualTo(150);
    }

    private DomainEvent captureEvent() {
        ArgumentCaptor<DomainEvent> captor = ArgumentCaptor.forClass(DomainEvent.class);
        verify(events).publish(captor.capture());
        return captor.getValue();
    }
}
