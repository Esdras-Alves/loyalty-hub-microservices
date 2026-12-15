package com.loyaltyhub.ledger.api;

import com.loyaltyhub.commons.security.LoyaltySecurityAutoConfiguration;
import com.loyaltyhub.commons.web.LoyaltyWebAutoConfiguration;
import com.loyaltyhub.ledger.entry.LedgerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AccountController.class)
@ImportAutoConfiguration({LoyaltyWebAutoConfiguration.class, LoyaltySecurityAutoConfiguration.class})
class AccountControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private LedgerService ledgerService;
    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void customerReadsOwnBalance() throws Exception {
        when(ledgerService.summary(eq("ana"), any()))
                .thenReturn(new LedgerService.AccountSummary("ana", 1_200, 100, null));

        mvc.perform(get("/api/v1/accounts/ana").with(jwt()
                        .jwt(token -> token.claim("preferred_username", "ana"))
                        .authorities(new SimpleGrantedAuthority("ROLE_customer"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(1_200));
    }

    @Test
    void customerCannotReadAnotherCustomersBalance() throws Exception {
        mvc.perform(get("/api/v1/accounts/bia").with(jwt()
                        .jwt(token -> token.claim("preferred_username", "ana"))
                        .authorities(new SimpleGrantedAuthority("ROLE_customer"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanReadAnyBalanceForSupport() throws Exception {
        when(ledgerService.summary(eq("bia"), any()))
                .thenReturn(new LedgerService.AccountSummary("bia", 0, 0, null));

        mvc.perform(get("/api/v1/accounts/bia").with(jwt()
                        .jwt(token -> token.claim("preferred_username", "admin"))
                        .authorities(new SimpleGrantedAuthority("ROLE_admin"))))
                .andExpect(status().isOk());
    }

    @Test
    void anonymousIsRejected() throws Exception {
        mvc.perform(get("/api/v1/accounts/ana")).andExpect(status().isUnauthorized());
    }
}
