package com.loyaltyhub.ledger.entry;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Lançamento imutável do extrato (exceto {@code remainingPoints} dos créditos, que funciona
 * como um "lote" consumido em ordem FIFO de vencimento). O índice único (type, sourceId)
 * impede lançar duas vezes a mesma compra, resgate ou expiração.
 */
@Document("ledger_entries")
@CompoundIndex(name = "type_source_unique", def = "{'type': 1, 'sourceId': 1}", unique = true)
@CompoundIndex(name = "customer_statement", def = "{'customerId': 1, 'createdAt': -1}")
@CompoundIndex(name = "customer_lots", def = "{'customerId': 1, 'type': 1, 'expiresAt': 1}")
@CompoundIndex(name = "expiration_scan", def = "{'type': 1, 'expiresAt': 1, 'remainingPoints': 1}")
public class LedgerEntry {

    @Id
    private String id;
    private String customerId;
    private EntryType type;
    private long points;
    private long remainingPoints;
    private Instant expiresAt;
    private String sourceId;
    private Instant createdAt;

    protected LedgerEntry() {
    }

    private LedgerEntry(String customerId, EntryType type, long points, String sourceId) {
        if (points <= 0) {
            throw new IllegalArgumentException("A quantidade de pontos deve ser positiva");
        }
        this.customerId = customerId;
        this.type = type;
        this.points = points;
        this.sourceId = sourceId;
        this.createdAt = Instant.now();
    }

    public static LedgerEntry credit(String customerId, long points, String purchaseId, Instant expiresAt) {
        LedgerEntry entry = new LedgerEntry(customerId, EntryType.CREDIT, points, purchaseId);
        entry.remainingPoints = points;
        entry.expiresAt = expiresAt;
        return entry;
    }

    public static LedgerEntry debit(String customerId, long points, String redemptionId) {
        return new LedgerEntry(customerId, EntryType.DEBIT, points, redemptionId);
    }

    public static LedgerEntry expiration(String customerId, long points, String creditEntryId) {
        return new LedgerEntry(customerId, EntryType.EXPIRATION, points, creditEntryId);
    }

    /** Consome pontos deste lote de crédito. */
    public void consume(long amount) {
        if (type != EntryType.CREDIT) {
            throw new IllegalStateException("Somente créditos podem ser consumidos");
        }
        if (amount <= 0 || amount > remainingPoints) {
            throw new IllegalArgumentException("Consumo inválido: %d de %d disponíveis".formatted(amount, remainingPoints));
        }
        remainingPoints -= amount;
    }

    /** Zera o lote e devolve quantos pontos expiraram. */
    public long expireRemaining() {
        long expired = remainingPoints;
        remainingPoints = 0;
        return expired;
    }

    public boolean isExpiredAt(Instant instant) {
        return type == EntryType.CREDIT && expiresAt != null && !expiresAt.isAfter(instant);
    }

    public String getId() { return id; }
    public String getCustomerId() { return customerId; }
    public EntryType getType() { return type; }
    public long getPoints() { return points; }
    public long getRemainingPoints() { return remainingPoints; }
    public Instant getExpiresAt() { return expiresAt; }
    public String getSourceId() { return sourceId; }
    public Instant getCreatedAt() { return createdAt; }
}
