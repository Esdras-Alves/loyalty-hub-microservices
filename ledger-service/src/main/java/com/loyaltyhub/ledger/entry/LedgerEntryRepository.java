package com.loyaltyhub.ledger.entry;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.Instant;
import java.util.List;

public interface LedgerEntryRepository extends MongoRepository<LedgerEntry, String> {

    Page<LedgerEntry> findByCustomerIdOrderByCreatedAtDesc(String customerId, Pageable pageable);

    /** Lotes com saldo do cliente, do que vence primeiro para o último (FIFO). */
    @Query(value = "{ 'customerId': ?0, 'type': 'CREDIT', 'remainingPoints': { $gt: 0 } }", sort = "{ 'expiresAt': 1 }")
    List<LedgerEntry> findAvailableLots(String customerId);

    @Query(value = "{ 'type': 'CREDIT', 'remainingPoints': { $gt: 0 }, 'expiresAt': { $lte: ?0 } }",
            fields = "{ '_id': 1 }", sort = "{ 'expiresAt': 1 }")
    List<LedgerEntry> findExpiredLots(Instant now, Pageable pageable);
}
