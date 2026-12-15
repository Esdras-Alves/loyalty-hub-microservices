package com.loyaltyhub.commons.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AccessPolicyTest {

    private final AccessPolicy access = new AccessPolicy();
    private final KeycloakJwtAuthenticationConverter converter = new KeycloakJwtAuthenticationConverter();

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private void login(String username, List<String> roles, Map<String, Object> extraClaims) {
        Jwt.Builder builder = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("uuid-" + username)
                .claim("preferred_username", username)
                .claim("realm_access", Map.of("roles", roles))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60));
        extraClaims.forEach(builder::claim);
        SecurityContextHolder.getContext().setAuthentication(converter.convert(builder.build()));
    }

    @Test
    void customerCanOnlyAccessOwnData() {
        login("ana", List.of("customer"), Map.of());

        assertThat(access.customerId()).contains("ana");
        assertThat(access.isSelfOrAdmin("ana")).isTrue();
        assertThat(access.isSelfOrAdmin("bia")).isFalse();
        assertThat(access.canActAsPartner("sky-airlines")).isFalse();
    }

    @Test
    void adminCanAccessAnyCustomerAndPartner() {
        login("admin", List.of("admin"), Map.of());

        assertThat(access.isSelfOrAdmin("ana")).isTrue();
        assertThat(access.canActAsPartner("sky-airlines")).isTrue();
    }

    @Test
    void partnerIsBoundToItsPartnerIdClaim() {
        login("service-account-partner-sky-airlines", List.of("partner"), Map.of("partner_id", "sky-airlines"));

        assertThat(access.canActAsPartner("sky-airlines")).isTrue();
        assertThat(access.canActAsPartner("market-plus")).isFalse();
        assertThat(access.isSelfOrAdmin("service-account-partner-sky-airlines")).isFalse();
    }

    @Test
    void anonymousHasNoAccess() {
        assertThat(access.isSelfOrAdmin("ana")).isFalse();
        assertThat(access.canActAsPartner("sky-airlines")).isFalse();
        assertThat(access.customerId()).isEmpty();
    }
}
