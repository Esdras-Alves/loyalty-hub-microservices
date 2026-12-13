package com.loyaltyhub.accrual.partner;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * Popula parceiros de exemplo para facilitar a demonstração local.
 */
@Component
@ConditionalOnProperty(name = "loyalty.seed.enabled", havingValue = "true", matchIfMissing = true)
class PartnerDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PartnerDataSeeder.class);

    private final PartnerRuleRepository repository;

    PartnerDataSeeder(PartnerRuleRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (repository.count() > 0) {
            return;
        }
        repository.saveAll(List.of(
                new PartnerRule("sky-airlines", "Sky Airlines", new BigDecimal("2.0"), BigDecimal.ZERO, true),
                new PartnerRule("market-plus", "Market Plus", new BigDecimal("1.0"), new BigDecimal("10.00"), true),
                new PartnerRule("fuel-go", "Fuel Go", new BigDecimal("0.5"), new BigDecimal("50.00"), true)
        ));
        log.info("Parceiros de exemplo criados");
    }
}
