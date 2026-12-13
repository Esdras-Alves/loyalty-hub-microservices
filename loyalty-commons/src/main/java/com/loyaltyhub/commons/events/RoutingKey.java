package com.loyaltyhub.commons.events;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Define a routing key usada para publicar o evento no exchange {@link LoyaltyTopology#EVENTS_EXCHANGE}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface RoutingKey {

    String value();
}
