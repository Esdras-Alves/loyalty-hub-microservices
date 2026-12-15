package com.loyaltyhub.gateway;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * @param allowedOrigins origens do front-end autorizadas pelo CORS (micro-frontends)
 */
@ConfigurationProperties("loyalty.gateway")
public record GatewayProperties(@DefaultValue("http://localhost:5173") List<String> allowedOrigins) {
}
