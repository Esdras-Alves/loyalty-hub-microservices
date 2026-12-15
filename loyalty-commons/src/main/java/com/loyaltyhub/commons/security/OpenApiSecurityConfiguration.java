package com.loyaltyhub.commons.security;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * Adiciona o botão "Authorize" (Bearer JWT) no Swagger UI de cada serviço.
 */
@AutoConfiguration
@ConditionalOnClass(OpenAPI.class)
public class OpenApiSecurityConfiguration {

    private static final String BEARER = "bearer-jwt";

    @Bean
    @ConditionalOnMissingBean(OpenAPI.class)
    OpenAPI loyaltyOpenApi() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                        .description("Token do Keycloak (realm loyalty). Veja o README para obter um.")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}
