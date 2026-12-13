package com.loyaltyhub.ledger.entry;

import com.loyaltyhub.commons.events.PointsCredited;
import com.loyaltyhub.commons.events.PointsDebitRejected;
import com.loyaltyhub.commons.events.PointsDebited;
import com.loyaltyhub.commons.events.PointsExpired;
import com.loyaltyhub.commons.events.PurchaseRegistered;
import com.loyaltyhub.commons.events.RedemptionRequested;
import com.loyaltyhub.commons.inbox.IdempotencyGuard;
import com.loyaltyhub.commons.outbox.OutboxEventPublisher;
import com.loyaltyhub.ledger.PointsProperties;
import com.loyaltyhub.ledger.account.Account;
import com.loyaltyhub.ledger.account.AccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class LedgerService {

    static final String CONSUMER = "ledger";
    private static final Logger log = LoggerFactory.getLogger(LedgerService.class);

    private final AccountRepository accounts;
    private final LedgerEntryRepository entries;
    private final IdempotencyGuard idempotency;
    private final OutboxEventPublisher events;
    private final PointsProperties properties;

    public LedgerService(AccountRepository accounts, LedgerEntryRepository entries, IdempotencyGuard idempotency,
                         OutboxEventPublisher events, PointsProperties properties) {
        this.accounts = accounts;
        this.entries = entries;
        this.idempotency = idempotency;
        this.events = events;
        this.properties = properties;
    }

    @Transactional
    public void credit(PurchaseRegistered event) {
        if (!idempotency.firstTime(CONSUMER, event.eventId())) {
            log.info("Evento {} já processado, ignorando", event.eventId());
            return;
        }
        Account account = accounts.findById(event.customerId()).orElseGet(() -> Account.open(event.customerId()));
        Instant expiresAt = event.occurredAt().plus(properties.validity());

        LedgerEntry entry = entries.save(LedgerEntry.credit(event.customerId(), event.points(),
                event.purchaseId(), expiresAt));
        account.credit(event.points());
        accounts.save(account);

        events.publish(PointsCredited.of(account.getCustomerId(), entry.getId(), event.purchaseId(),
                event.points(), account.getBalance(), expiresAt));
        log.info("Creditados {} pontos para {} (saldo {})", event.points(), account.getCustomerId(), account.getBalance());
    }

    /**
     * Passo do saga de resgate: debita os pontos ou responde com rejeição.
     * Em ambos os casos o rewards-service recebe uma resposta e finaliza o resgate.
     */
    @Transactional
    public void debit(RedemptionRequested event) {
        if (!idempotency.firstTime(CONSUMER, event.eventId())) {
            log.info("Evento {} já processado, ignorando", event.eventId());
            return;
        }
        Account account = accounts.findById(event.customerId()).orElseGet(() -> Account.open(event.customerId()));
        if (!account.canAfford(event.points())) {
            events.publish(PointsDebitRejected.of(event.redemptionId(), event.customerId(), event.points(),
                    account.getBalance(), PointsDebitRejected.INSUFFICIENT_BALANCE));
            log.info("Resgate {} rejeitado: saldo {} < {}", event.redemptionId(), account.getBalance(), event.points());
            return;
        }

        List<PointsAllocator.Allocation> allocations =
                PointsAllocator.allocate(entries.findAvailableLots(event.customerId()), event.points());
        allocations.forEach(allocation -> allocation.lot().consume(allocation.points()));
        entries.saveAll(allocations.stream().map(PointsAllocator.Allocation::lot).toList());
        entries.save(LedgerEntry.debit(event.customerId(), event.points(), event.redemptionId()));
        account.debit(event.points());
        accounts.save(account);

        events.publish(PointsDebited.of(event.redemptionId(), event.customerId(), event.points(), account.getBalance()));
        log.info("Debitados {} pontos de {} para o resgate {}", event.points(), event.customerId(), event.redemptionId());
    }

    public List<String> findExpiredLotIds(Instant now, int limit) {
        return entries.findExpiredLots(now, PageRequest.of(0, limit)).stream().map(LedgerEntry::getId).toList();
    }

    /** Expira um lote em transação própria, para que uma falha não afete os demais. */
    @Transactional
    public void expireLot(String lotId, Instant now) {
        LedgerEntry lot = entries.findById(lotId).orElse(null);
        if (lot == null || lot.getRemainingPoints() == 0 || !lot.isExpiredAt(now)) {
            return;
        }
        Account account = accounts.findById(lot.getCustomerId())
                .orElseThrow(() -> new IllegalStateException("Conta inexistente para o lote " + lotId));

        long expired = lot.expireRemaining();
        entries.save(lot);
        entries.save(LedgerEntry.expiration(lot.getCustomerId(), expired, lot.getId()));
        account.debit(expired);
        accounts.save(account);

        events.publish(PointsExpired.of(account.getCustomerId(), lot.getId(), expired, account.getBalance()));
        log.info("Expirados {} pontos de {} (lote {})", expired, account.getCustomerId(), lotId);
    }

    public AccountSummary summary(String customerId, Instant now) {
        long balance = accounts.findById(customerId).map(Account::getBalance).orElse(0L);
        List<LedgerEntry> lots = entries.findAvailableLots(customerId);
        Instant horizon = now.plus(java.time.Duration.ofDays(30));
        long expiringSoon = lots.stream()
                .filter(lot -> lot.getExpiresAt().isBefore(horizon))
                .mapToLong(LedgerEntry::getRemainingPoints)
                .sum();
        Instant nextExpiration = lots.isEmpty() ? null : lots.get(0).getExpiresAt();
        return new AccountSummary(customerId, balance, expiringSoon, nextExpiration);
    }

    public Page<LedgerEntry> statement(String customerId, Pageable pageable) {
        return entries.findByCustomerIdOrderByCreatedAtDesc(customerId, pageable);
    }

    public record AccountSummary(String customerId, long balance, long pointsExpiringIn30Days, Instant nextExpiration) {
    }
}
