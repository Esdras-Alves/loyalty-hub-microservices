package com.loyaltyhub.accrual.purchase;

import com.loyaltyhub.commons.security.LoyaltySecurityAutoConfiguration;
import com.loyaltyhub.commons.web.LoyaltyWebAutoConfiguration;
import com.loyaltyhub.commons.web.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PurchaseController.class)
@ImportAutoConfiguration({LoyaltyWebAutoConfiguration.class, LoyaltySecurityAutoConfiguration.class})
class PurchaseControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private PurchaseService service;
    @MockitoBean
    private JwtDecoder jwtDecoder;

    private static final String VALID_BODY = """
            {"partnerId":"sky-airlines","externalId":"order-1","customerId":"c-1","amount":150.00,"currency":"BRL"}
            """;

    private static JwtRequestPostProcessor partner(String partnerId) {
        return jwt().jwt(token -> token.claim("partner_id", partnerId))
                .authorities(new SimpleGrantedAuthority("ROLE_partner"));
    }

    private static JwtRequestPostProcessor customer(String username) {
        return jwt().jwt(token -> token.claim("preferred_username", username))
                .authorities(new SimpleGrantedAuthority("ROLE_customer"));
    }

    private static Purchase purchase() {
        return new Purchase("sky-airlines", "order-1", "c-1", new BigDecimal("150.00"), "BRL", 300);
    }

    @Test
    void returns201WithLocationForNewPurchase() throws Exception {
        when(service.register(any())).thenReturn(new PurchaseService.RegistrationResult(purchase(), true));

        mvc.perform(post("/api/v1/purchases").with(partner("sky-airlines"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(header().exists("X-Correlation-Id"))
                .andExpect(jsonPath("$.points").value(300));
    }

    @Test
    void returns200ForReplayedPurchase() throws Exception {
        when(service.register(any())).thenReturn(new PurchaseService.RegistrationResult(purchase(), false));

        mvc.perform(post("/api/v1/purchases").with(partner("sky-airlines"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isOk());
    }

    @Test
    void returns401WithoutToken() throws Exception {
        mvc.perform(post("/api/v1/purchases").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void partnerCannotRegisterPurchaseForAnotherPartner() throws Exception {
        mvc.perform(post("/api/v1/purchases").with(partner("market-plus"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isForbidden());
        verify(service, never()).register(any());
    }

    @Test
    void customerCannotRegisterPurchases() throws Exception {
        mvc.perform(post("/api/v1/purchases").with(customer("c-1"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerSeesOwnPurchaseButNotOthers() throws Exception {
        when(service.get("p-1")).thenReturn(purchase());

        mvc.perform(get("/api/v1/purchases/p-1").with(customer("c-1"))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/purchases/p-1").with(customer("someone-else"))).andExpect(status().isForbidden());
    }

    @Test
    void returns400ForInvalidPayload() throws Exception {
        mvc.perform(post("/api/v1/purchases").with(partner("sky-airlines"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"partnerId":"sky-airlines","externalId":"","customerId":"c","amount":-1,"currency":"reais"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsProblemDetailFor404() throws Exception {
        when(service.get("missing")).thenThrow(new ResourceNotFoundException("Compra", "missing"));

        mvc.perform(get("/api/v1/purchases/missing").with(customer("c-1")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Recurso não encontrado"));
    }
}
