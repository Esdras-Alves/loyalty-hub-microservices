package com.loyaltyhub.ledger.entry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Varre periodicamente os lotes vencidos. Em produção com várias réplicas,
 * o próximo passo seria um lock distribuído (ex.: ShedLock); a idempotência do
 * {@link LedgerService#expireLot} já impede expiração duplicada.
 */
@Component
class ExpirationJob {

    private static final Logger log = LoggerFactory.getLogger(ExpirationJob.class);
    private static final int BATCH_SIZE = 500;

    private final LedgerService ledgerService;

    ExpirationJob(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @Scheduled(cron = "${loyalty.points.expiration-cron:0 */5 * * * *}")
    void expirePoints() {
        Instant now = Instant.now();
        List<String> lotIds = ledgerService.findExpiredLotIds(now, BATCH_SIZE);
        if (lotIds.isEmpty()) {
            return;
        }
        log.info("Expirando {} lotes de pontos", lotIds.size());
        for (String lotId : lotIds) {
            try {
                ledgerService.expireLot(lotId, now);
            } catch (RuntimeException e) {
                log.error("Falha ao expirar lote {}: {}", lotId, e.getMessage(), e);
            }
        }
    }
}
