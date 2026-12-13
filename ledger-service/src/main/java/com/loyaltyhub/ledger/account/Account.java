package com.loyaltyhub.ledger.account;

import com.loyaltyhub.commons.web.BusinessRuleException;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Saldo consolidado do cliente. O {@link Version} garante lock otimista:
 * duas atualizações concorrentes no mesmo saldo não se sobrescrevem.
 * Invariante: balance == soma de remainingPoints dos créditos do cliente.
 */
@Document("accounts")
public class Account {

    @Id
    private String customerId;
    private long balance;
    @Version
    private Long version;
    private Instant createdAt;
    private Instant updatedAt;

    protected Account() {
    }

    private Account(String customerId) {
        this.customerId = customerId;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public static Account open(String customerId) {
        return new Account(customerId);
    }

    public void credit(long points) {
        requirePositive(points);
        this.balance += points;
        this.updatedAt = Instant.now();
    }

    public void debit(long points) {
        requirePositive(points);
        if (points > balance) {
            throw new BusinessRuleException("INSUFFICIENT_BALANCE",
                    "Saldo insuficiente: %d pontos disponíveis, %d solicitados".formatted(balance, points));
        }
        this.balance -= points;
        this.updatedAt = Instant.now();
    }

    public boolean canAfford(long points) {
        return balance >= points;
    }

    private static void requirePositive(long points) {
        if (points <= 0) {
            throw new IllegalArgumentException("A quantidade de pontos deve ser positiva");
        }
    }

    public String getCustomerId() { return customerId; }
    public long getBalance() { return balance; }
    public Long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
