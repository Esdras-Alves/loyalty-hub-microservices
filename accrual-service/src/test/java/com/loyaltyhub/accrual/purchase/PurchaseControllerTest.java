package com.loyaltyhub.accrual.purchase;

import com.loyaltyhub.commons.web.LoyaltyWebAutoConfiguration;
import com.loyaltyhub.commons.web.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PurchaseController.class)
@ImportAutoConfiguration(LoyaltyWebAutoConfiguration.class)
class PurchaseControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private PurchaseService service;

    private static final String VALID_BODY = """
            {"partnerId":"sky-airlines","externalId":"order-1","customerId":"c-1","amount":150.00,"currency":"BRL"}
            """;

    @Test
    void returns201WithLocationForNewPurchase() throws Exception {
        Purchase purchase = new Purchase("sky-airlines", "order-1", "c-1", new BigDecimal("150.00"), "BRL", 300);
        when(service.register(any())).thenReturn(new PurchaseService.RegistrationResult(purchase, true));

        mvc.perform(post("/api/v1/purchases").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(header().exists("X-Correlation-Id"))
                .andExpect(jsonPath("$.points").value(300));
    }

    @Test
    void returns200ForReplayedPurchase() throws Exception {
        Purchase purchase = new Purchase("sky-airlines", "order-1", "c-1", new BigDecimal("150.00"), "BRL", 300);
        when(service.register(any())).thenReturn(new PurchaseService.RegistrationResult(purchase, false));

        mvc.perform(post("/api/v1/purchases").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isOk());
    }

    @Test
    void returns400ForInvalidPayload() throws Exception {
        mvc.perform(post("/api/v1/purchases").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"partnerId":"","externalId":"o","customerId":"c","amount":-1,"currency":"reais"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsProblemDetailFor404() throws Exception {
        when(service.get("missing")).thenThrow(new ResourceNotFoundException("Compra", "missing"));

        mvc.perform(get("/api/v1/purchases/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Recurso não encontrado"));
    }
}
