package com.loyaltyhub.accrual.purchase;

import com.loyaltyhub.accrual.partner.PartnerRule;
import com.loyaltyhub.accrual.partner.PartnerRuleRepository;
import com.loyaltyhub.commons.events.PurchaseRegistered;
import com.loyaltyhub.commons.outbox.OutboxEventPublisher;
import com.loyaltyhub.commons.web.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PurchaseService {

    private static final Logger log = LoggerFactory.getLogger(PurchaseService.class);

    private final PurchaseRepository purchases;
    private final PartnerRuleRepository partnerRules;
    private final PointsCalculator calculator;
    private final OutboxEventPublisher events;

    public PurchaseService(PurchaseRepository purchases, PartnerRuleRepository partnerRules,
                           PointsCalculator calculator, OutboxEventPublisher events) {
        this.purchases = purchases;
        this.partnerRules = partnerRules;
        this.calculator = calculator;
        this.events = events;
    }

    /**
     * Registra a compra e o evento {@link PurchaseRegistered} na mesma transação.
     * Reenvios com o mesmo externalId devolvem a compra original sem gerar novos pontos.
     */
    @Transactional
    public RegistrationResult register(RegisterPurchaseCommand command) {
        var existing = purchases.findByPartnerIdAndExternalId(command.partnerId(), command.externalId());
        if (existing.isPresent()) {
            log.info("Compra {} do parceiro {} já registrada, retornando original",
                    command.externalId(), command.partnerId());
            return new RegistrationResult(existing.get(), false);
        }

        PartnerRule rule = partnerRules.findById(command.partnerId())
                .orElseThrow(() -> new ResourceNotFoundException("Parceiro", command.partnerId()));
        long points = calculator.calculate(rule, command.amount());

        Purchase purchase = purchases.save(new Purchase(command.partnerId(), command.externalId(),
                command.customerId(), command.amount(), command.currency(), points));

        if (points > 0) {
            events.publish(PurchaseRegistered.of(purchase.getId(), purchase.getPartnerId(),
                    purchase.getCustomerId(), purchase.getAmount(), purchase.getCurrency(), points));
        }
        log.info("Compra {} registrada: cliente={} pontos={}", purchase.getId(), purchase.getCustomerId(), points);
        return new RegistrationResult(purchase, true);
    }

    public Purchase get(String id) {
        return purchases.findById(id).orElseThrow(() -> new ResourceNotFoundException("Compra", id));
    }

    public Page<Purchase> listByCustomer(String customerId, Pageable pageable) {
        return purchases.findByCustomerIdOrderByCreatedAtDesc(customerId, pageable);
    }

    public record RegistrationResult(Purchase purchase, boolean created) {
    }
}
