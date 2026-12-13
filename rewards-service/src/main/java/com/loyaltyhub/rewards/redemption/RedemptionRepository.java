package com.loyaltyhub.rewards.redemption;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface RedemptionRepository extends MongoRepository<Redemption, String> {

    Page<Redemption> findByCustomerIdOrderByCreatedAtDesc(String customerId, Pageable pageable);
}
