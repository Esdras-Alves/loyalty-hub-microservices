package com.loyaltyhub.ledger.entry;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PointsAllocatorTest {

    private final Instant now = Instant.parse("2026-01-01T00:00:00Z");

    private LedgerEntry lot(long points, int daysToExpire) {
        return LedgerEntry.credit("c", points, "p-" + points + "-" + daysToExpire, now.plus(daysToExpire, ChronoUnit.DAYS));
    }

    @Test
    void consumesLotsThatExpireFirst() {
        LedgerEntry soon = lot(100, 10);
        LedgerEntry later = lot(300, 200);

        var allocations = PointsAllocator.allocate(List.of(soon, later), 250);

        assertThat(allocations).extracting(PointsAllocator.Allocation::lot).containsExactly(soon, later);
        assertThat(allocations).extracting(PointsAllocator.Allocation::points).containsExactly(100L, 150L);
    }

    @Test
    void stopsAsSoonAsAmountIsCovered() {
        var allocations = PointsAllocator.allocate(List.of(lot(500, 10), lot(300, 20)), 200);

        assertThat(allocations).singleElement().extracting(PointsAllocator.Allocation::points).isEqualTo(200L);
    }

    @Test
    void failsWhenLotsAreNotEnough() {
        assertThatThrownBy(() -> PointsAllocator.allocate(List.of(lot(50, 10)), 51))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void consumingMoreThanRemainingIsRejected() {
        LedgerEntry entry = lot(10, 1);
        entry.consume(4);

        assertThat(entry.getRemainingPoints()).isEqualTo(6);
        assertThatThrownBy(() -> entry.consume(7)).isInstanceOf(IllegalArgumentException.class);
    }
}
