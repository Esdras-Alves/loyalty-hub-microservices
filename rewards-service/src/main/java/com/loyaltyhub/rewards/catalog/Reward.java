package com.loyaltyhub.rewards.catalog;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document("rewards")
public class Reward {

    @Id
    private String id;
    @Indexed(unique = true)
    private String sku;
    private String name;
    private String description;
    private long pointsCost;
    private int stock;
    private String imageUrl;
    private boolean active;
    private Instant createdAt;

    protected Reward() {
    }

    public Reward(String sku, String name, String description, long pointsCost, int stock, String imageUrl) {
        this.sku = sku;
        this.name = name;
        this.description = description;
        this.pointsCost = pointsCost;
        this.stock = stock;
        this.imageUrl = imageUrl;
        this.active = true;
        this.createdAt = Instant.now();
    }

    public String getId() { return id; }
    public String getSku() { return sku; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public long getPointsCost() { return pointsCost; }
    public int getStock() { return stock; }
    public String getImageUrl() { return imageUrl; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
}
