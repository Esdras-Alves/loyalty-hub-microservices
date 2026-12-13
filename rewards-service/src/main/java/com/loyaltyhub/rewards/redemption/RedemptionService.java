package com.loyaltyhub.rewards.redemption;

import com.loyaltyhub.commons.events.PointsDebitRejected;
import com.loyaltyhub.commons.events.PointsDebited;
import com.loyaltyhub.commons.events.RedemptionConfirmed;
import com.loyaltyhub.commons.events.RedemptionRejected;
import com.loyaltyhub.commons.events.RedemptionRequested;
import com.loyaltyhub.commons.inbox.IdempotencyGuard;
import com.loyaltyhub.commons.outbox.OutboxEventPublisher;
import com.loyaltyhub.commons.web.ResourceNotFoundException;
import com.loyaltyhub.rewards.catalog.Reward;
import com.loyaltyhub.rewards.catalog.RewardStock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orquestra o resgate como um saga coreografado:
 * <ol>
 *     <li>reserva o estoque e emite {@link RedemptionRequested};</li>
 *     <li>o ledger responde com {@link PointsDebited} ou {@link PointsDebitRejected};</li>
 *     <li>confirma o resgate, ou rejeita e devolve o estoque (ação compensatória).</li>
 * </ol>
 */
@Service
public class RedemptionService {

    static final String CONSUMER = "rewards";
    private static final Logger log = LoggerFactory.getLogger(RedemptionService.class);

    private final RedemptionRepository redemptions;
    private final RewardStock stock;
    private final IdempotencyGuard idempotency;
    private final OutboxEventPublisher events;

    public RedemptionService(RedemptionRepository redemptions, RewardStock stock, IdempotencyGuard idempotency,
                             OutboxEventPublisher events) {
        this.redemptions = redemptions;
        this.stock = stock;
        this.idempotency = idempotency;
        this.events = events;
    }

    @Transactional
    public Redemption request(String customerId, String rewardId) {
        Reward reward = stock.reserve(rewardId);
        Redemption redemption = redemptions.save(
                new Redemption(customerId, reward.getId(), reward.getName(), reward.getPointsCost()));
        events.publish(RedemptionRequested.of(redemption.getId(), customerId, reward.getId(), reward.getName(),
                reward.getPointsCost()));
        log.info("Resgate {} solicitado: cliente={} recompensa={} pontos={}", redemption.getId(), customerId,
                reward.getId(), reward.getPointsCost());
        return redemption;
    }

    @Transactional
    public void onPointsDebited(PointsDebited event) {
        if (!idempotency.firstTime(CONSUMER, event.eventId())) {
            return;
        }
        Redemption redemption = find(event.redemptionId());
        if (!redemption.isPending()) {
            log.warn("Resgate {} já estava {}, ignorando débito", redemption.getId(), redemption.getStatus());
            return;
        }
        redemption.confirm();
        redemptions.save(redemption);
        events.publish(RedemptionConfirmed.of(redemption.getId(), redemption.getCustomerId(), redemption.getRewardId(),
                redemption.getRewardName(), redemption.getPoints()));
        log.info("Resgate {} confirmado", redemption.getId());
    }

    @Transactional
    public void onPointsDebitRejected(PointsDebitRejected event) {
        if (!idempotency.firstTime(CONSUMER, event.eventId())) {
            return;
        }
        Redemption redemption = find(event.redemptionId());
        if (!redemption.isPending()) {
            log.warn("Resgate {} já estava {}, ignorando rejeição", redemption.getId(), redemption.getStatus());
            return;
        }
        redemption.reject(event.reason());
        redemptions.save(redemption);
        stock.release(redemption.getRewardId());
        events.publish(RedemptionRejected.of(redemption.getId(), redemption.getCustomerId(), redemption.getRewardId(),
                redemption.getRewardName(), event.reason()));
        log.info("Resgate {} rejeitado ({}), estoque devolvido", redemption.getId(), event.reason());
    }

    public Redemption find(String id) {
        return redemptions.findById(id).orElseThrow(() -> new ResourceNotFoundException("Resgate", id));
    }

    public Page<Redemption> listByCustomer(String customerId, Pageable pageable) {
        return redemptions.findByCustomerIdOrderByCreatedAtDesc(customerId, pageable);
    }
}
