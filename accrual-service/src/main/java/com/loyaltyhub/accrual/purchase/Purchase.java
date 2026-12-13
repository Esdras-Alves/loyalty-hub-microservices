package com.loyaltyhub.accrual.purchase;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Compra registrada por um parceiro. O par (partnerId, externalId) é único,
 * o que torna o endpoint de registro idempotente para reenvios do parceiro.
 */
@Document("purchases")
@CompoundIndex(name = "partner_external_unique", def = "{'partnerId': 1, 'externalId': 1}", unique = true)
@CompoundIndex(name = "customer_createdAt", def = "{'customerId': 1, 'createdAt': -1}")
public class Purchase {

    @Id
    private String id;
    private String partnerId;
    private String externalId;
    private String customerId;
    private BigDecimal amount;
    private String currency;
    private long points;
    private Instant createdAt;

    protected Purchase() {
    }

    public Purchase(String partnerId, String externalId, String customerId, BigDecimal amount,
                    String currency, long points) {
        this.partnerId = partnerId;
        this.externalId = externalId;
        this.customerId = customerId;
        this.amount = amount;
        this.currency = currency;
        this.points = points;
        this.createdAt = Instant.now();
    }

    public String getId() { return id; }
    public String getPartnerId() { return partnerId; }
    public String getExternalId() { return externalId; }
    public String getCustomerId() { return customerId; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public long getPoints() { return points; }
    public Instant getCreatedAt() { return createdAt; }
}
