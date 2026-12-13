package com.loyaltyhub.rewards.catalog;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface RewardRepository extends MongoRepository<Reward, String> {

    List<Reward> findByActiveTrueOrderByPointsCostAsc();
}
