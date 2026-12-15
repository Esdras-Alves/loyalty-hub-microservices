package com.loyaltyhub.commons.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * @param publicGetPaths caminhos liberados sem token para leitura (ex.: catálogo público)
 */
@ConfigurationProperties("loyalty.security")
public record LoyaltySecurityProperties(@DefaultValue List<String> publicGetPaths) {
}
