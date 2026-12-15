package com.loyaltyhub.commons.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Objects;
import java.util.Optional;

/**
 * Regras de autorização reutilizadas nas anotações {@code @PreAuthorize}, por exemplo
 * {@code @PreAuthorize("@access.isSelfOrAdmin(#customerId)")}.
 * <p>
 * O id do cliente é o {@code preferred_username} do token; o parceiro vem do claim {@code partner_id}.
 */
public class AccessPolicy {

    public static final String PARTNER_ID_CLAIM = "partner_id";

    public boolean isAdmin() {
        return hasRole(Roles.ADMIN);
    }

    /** O usuário é o próprio cliente dono do recurso, ou um administrador (suporte). */
    public boolean isSelfOrAdmin(String customerId) {
        if (isAdmin()) {
            return true;
        }
        return hasRole(Roles.CUSTOMER) && customerId != null && customerId.equals(customerId().orElse(null));
    }

    /** O usuário é a integração do próprio parceiro, ou um administrador. */
    public boolean canActAsPartner(String partnerId) {
        if (isAdmin()) {
            return true;
        }
        return hasRole(Roles.PARTNER) && partnerId != null && partnerId.equals(partnerId().orElse(null));
    }

    public Optional<String> customerId() {
        Authentication authentication = authentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            String username = jwtAuth.getToken().getClaimAsString(KeycloakJwtAuthenticationConverter.USERNAME_CLAIM);
            if (username != null) {
                return Optional.of(username);
            }
        }
        return Optional.ofNullable(authentication).map(Authentication::getName);
    }

    public Optional<String> partnerId() {
        return Optional.ofNullable(authentication())
                .filter(JwtAuthenticationToken.class::isInstance)
                .map(auth -> ((JwtAuthenticationToken) auth).getToken().getClaimAsString(PARTNER_ID_CLAIM))
                .filter(Objects::nonNull);
    }

    public boolean hasRole(String role) {
        Authentication authentication = authentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> ("ROLE_" + role).equals(authority.getAuthority()));
    }

    private static Authentication authentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }
}
