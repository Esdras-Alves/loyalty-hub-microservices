package com.loyaltyhub.rewards.catalog;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ConditionalOnProperty(name = "loyalty.seed.enabled", havingValue = "true", matchIfMissing = true)
class RewardDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RewardDataSeeder.class);

    private final RewardRepository repository;

    RewardDataSeeder(RewardRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (repository.count() > 0) {
            return;
        }
        repository.saveAll(List.of(
                new Reward("COFFEE-01", "Café especial", "Um café grande em qualquer cafeteria parceira", 150, 500, null),
                new Reward("CINEMA-02", "Par de ingressos de cinema", "Válido de segunda a quinta", 800, 200, null),
                new Reward("HEADPHONE-03", "Fone Bluetooth", "Fone sem fio com cancelamento de ruído", 4_500, 30, null),
                new Reward("UPGRADE-04", "Upgrade de assento", "Upgrade para assento conforto em voo nacional", 6_000, 50, null),
                new Reward("TRIP-05", "Passagem nacional", "Trecho só de ida para qualquer capital", 25_000, 10, null)
        ));
        log.info("Catálogo de exemplo criado");
    }
}
