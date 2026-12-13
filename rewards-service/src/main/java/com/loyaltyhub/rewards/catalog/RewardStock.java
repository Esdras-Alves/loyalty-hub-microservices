package com.loyaltyhub.rewards.catalog;

import com.loyaltyhub.commons.web.BusinessRuleException;
import com.loyaltyhub.commons.web.ResourceNotFoundException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Reserva e devolução de estoque com operações atômicas do MongoDB ($inc condicional),
 * sem risco de vender a mesma unidade duas vezes sob concorrência.
 */
@Component
public class RewardStock {

    private final MongoTemplate mongoTemplate;

    public RewardStock(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public Reward reserve(String rewardId) {
        Query availableUnit = new Query(Criteria.where("_id").is(rewardId).and("active").is(true).and("stock").gt(0));
        Reward reward = mongoTemplate.findAndModify(availableUnit, new Update().inc("stock", -1),
                FindAndModifyOptions.options().returnNew(true), Reward.class);
        if (reward != null) {
            return reward;
        }
        Reward existing = mongoTemplate.findById(rewardId, Reward.class);
        if (existing == null || !existing.isActive()) {
            throw new ResourceNotFoundException("Recompensa", rewardId);
        }
        throw new BusinessRuleException("OUT_OF_STOCK", "A recompensa '%s' está esgotada".formatted(existing.getName()));
    }

    public void release(String rewardId) {
        mongoTemplate.updateFirst(new Query(Criteria.where("_id").is(rewardId)), new Update().inc("stock", 1), Reward.class);
    }
}
