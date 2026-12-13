package com.loyaltyhub.notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface NotificationRepository extends MongoRepository<Notification, String> {

    boolean existsBySourceEventId(String sourceEventId);

    Page<Notification> findByCustomerIdOrderByCreatedAtDesc(String customerId, Pageable pageable);
}
