package com.loyaltyhub.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository repository;

    public NotificationService(NotificationRepository repository) {
        this.repository = repository;
    }

    /**
     * Grava e "envia" a notificação. Nesta versão o envio é simulado por log;
     * a integração com um provedor real (ex.: Amazon SES) entraria aqui.
     */
    public void send(Notification notification) {
        if (repository.existsBySourceEventId(notification.getSourceEventId())) {
            log.info("Notificação do evento {} já enviada, ignorando", notification.getSourceEventId());
            return;
        }
        try {
            repository.save(notification);
        } catch (DuplicateKeyException e) {
            log.info("Notificação do evento {} gravada em paralelo, ignorando", notification.getSourceEventId());
            return;
        }
        log.info("[{}] para {}: {} - {}", notification.getChannel(), notification.getCustomerId(),
                notification.getTitle(), notification.getMessage());
    }

    public Page<Notification> listByCustomer(String customerId, Pageable pageable) {
        return repository.findByCustomerIdOrderByCreatedAtDesc(customerId, pageable);
    }
}
