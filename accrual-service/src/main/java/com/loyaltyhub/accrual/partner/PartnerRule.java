package com.loyaltyhub.accrual.partner;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Regra de acúmulo de um parceiro: quantos pontos cada unidade monetária gera
 * e o valor mínimo de compra para pontuar.
 */
@Document("partner_rules")
public class PartnerRule {

    @Id
    private String partnerId;
    private String name;
    private BigDecimal pointsPerCurrencyUnit;
    private BigDecimal minimumAmount;
    private boolean active;

    private Instant updatedAt;

    protected PartnerRule() {
    }

    public PartnerRule(String partnerId, String name, BigDecimal pointsPerCurrencyUnit,
                       BigDecimal minimumAmount, boolean active) {
        this.partnerId = partnerId;
        this.name = name;
        this.pointsPerCurrencyUnit = pointsPerCurrencyUnit;
        this.minimumAmount = minimumAmount;
        this.active = active;
        this.updatedAt = Instant.now();
    }

    public void update(String name, BigDecimal pointsPerCurrencyUnit, BigDecimal minimumAmount, boolean active) {
        this.name = name;
        this.pointsPerCurrencyUnit = pointsPerCurrencyUnit;
        this.minimumAmount = minimumAmount;
        this.active = active;
        this.updatedAt = Instant.now();
    }

    public String getPartnerId() { return partnerId; }
    public String getName() { return name; }
    public BigDecimal getPointsPerCurrencyUnit() { return pointsPerCurrencyUnit; }
    public BigDecimal getMinimumAmount() { return minimumAmount; }
    public boolean isActive() { return active; }
    public Instant getUpdatedAt() { return updatedAt; }
}
