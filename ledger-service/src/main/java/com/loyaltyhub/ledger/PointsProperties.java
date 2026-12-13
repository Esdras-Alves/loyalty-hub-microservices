package com.loyaltyhub.ledger;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * @param validity tempo de validade dos pontos creditados
 */
@ConfigurationProperties("loyalty.points")
public record PointsProperties(@DefaultValue("365d") Duration validity) {
}
