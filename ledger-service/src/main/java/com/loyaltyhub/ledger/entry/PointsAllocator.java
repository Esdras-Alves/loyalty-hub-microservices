package com.loyaltyhub.ledger.entry;

import java.util.ArrayList;
import java.util.List;

/**
 * Decide de quais lotes de crédito sai um débito: sempre dos que vencem primeiro,
 * para o cliente perder o mínimo possível de pontos por expiração.
 */
public final class PointsAllocator {

    public record Allocation(LedgerEntry lot, long points) {
    }

    private PointsAllocator() {
    }

    public static List<Allocation> allocate(List<LedgerEntry> lotsOrderedByExpiration, long points) {
        if (points <= 0) {
            throw new IllegalArgumentException("A quantidade de pontos deve ser positiva");
        }
        List<Allocation> allocations = new ArrayList<>();
        long missing = points;
        for (LedgerEntry lot : lotsOrderedByExpiration) {
            if (missing == 0) {
                break;
            }
            long taken = Math.min(lot.getRemainingPoints(), missing);
            if (taken > 0) {
                allocations.add(new Allocation(lot, taken));
                missing -= taken;
            }
        }
        if (missing > 0) {
            throw new IllegalStateException(
                    "Lotes insuficientes para debitar %d pontos (faltam %d)".formatted(points, missing));
        }
        return allocations;
    }
}
