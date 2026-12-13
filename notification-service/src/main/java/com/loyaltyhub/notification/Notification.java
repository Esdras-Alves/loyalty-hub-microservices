package com.loyaltyhub.notification;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Notificação enviada ao cliente. O índice único em {@code sourceEventId} garante
 * no máximo uma notificação por evento, mesmo com reentregas.
 */
@Document("notifications")
@CompoundIndex(name = "customer_createdAt", def = "{'customerId': 1, 'createdAt': -1}")
public class Notification {

    @Id
    private String id;
    @Indexed(unique = true)
    private String sourceEventId;
    private String customerId;
    private NotificationType type;
    private String channel;
    private String title;
    private String message;
    private Instant createdAt;

    protected Notification() {
    }

    public Notification(String sourceEventId, String customerId, NotificationType type, String title, String message) {
        this.sourceEventId = sourceEventId;
        this.customerId = customerId;
        this.type = type;
        this.channel = "EMAIL";
        this.title = title;
        this.message = message;
        this.createdAt = Instant.now();
    }

    public String getId() { return id; }
    public String getSourceEventId() { return sourceEventId; }
    public String getCustomerId() { return customerId; }
    public NotificationType getType() { return type; }
    public String getChannel() { return channel; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public Instant getCreatedAt() { return createdAt; }
}
