package com.loyaltyhub.notification;

import com.loyaltyhub.commons.events.PointsCredited;
import com.loyaltyhub.commons.events.PointsExpired;
import com.loyaltyhub.commons.events.RedemptionConfirmed;
import com.loyaltyhub.commons.events.RedemptionRejected;
import org.springframework.amqp.rabbit.annotation.RabbitHandler;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RabbitListener(queues = NotificationListener.QUEUE)
class NotificationListener {

    static final String QUEUE = "notification.customer-events";

    private final NotificationComposer composer;
    private final NotificationService service;

    NotificationListener(NotificationComposer composer, NotificationService service) {
        this.composer = composer;
        this.service = service;
    }

    @RabbitHandler
    void on(PointsCredited event) {
        service.send(composer.compose(event));
    }

    @RabbitHandler
    void on(PointsExpired event) {
        service.send(composer.compose(event));
    }

    @RabbitHandler
    void on(RedemptionConfirmed event) {
        service.send(composer.compose(event));
    }

    @RabbitHandler
    void on(RedemptionRejected event) {
        service.send(composer.compose(event));
    }
}
