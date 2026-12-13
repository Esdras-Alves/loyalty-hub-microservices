package com.loyaltyhub.accrual.purchase;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface PurchaseRepository extends MongoRepository<Purchase, String> {

    Optional<Purchase> findByPartnerIdAndExternalId(String partnerId, String externalId);

    Page<Purchase> findByCustomerIdOrderByCreatedAtDesc(String customerId, Pageable pageable);
}
