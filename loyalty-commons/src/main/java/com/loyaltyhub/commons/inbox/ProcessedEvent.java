package com.loyaltyhub.commons.inbox;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document("processed_events")
public class ProcessedEvent {

    @Id
    private String id;

    @Indexed(expireAfter = "30d")
    private Instant processedAt;

    protected ProcessedEvent() {
    }

    public ProcessedEvent(String id) {
        this.id = id;
        this.processedAt = Instant.now();
    }

    public String getId() { return id; }
    public Instant getProcessedAt() { return processedAt; }
}
