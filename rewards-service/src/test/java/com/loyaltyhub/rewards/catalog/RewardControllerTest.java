package com.loyaltyhub.rewards.catalog;

import com.loyaltyhub.commons.security.LoyaltySecurityAutoConfiguration;
import com.loyaltyhub.commons.web.LoyaltyWebAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RewardController.class)
@ImportAutoConfiguration({LoyaltyWebAutoConfiguration.class, LoyaltySecurityAutoConfiguration.class})
@TestPropertySource(properties = "loyalty.security.public-get-paths=/api/v1/rewards,/api/v1/rewards/*")
class RewardControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private RewardRepository repository;
    @MockitoBean
    private JwtDecoder jwtDecoder;

    private static final String NEW_REWARD = """
            {"sku":"MUG-01","name":"Caneca","description":"Caneca térmica","pointsCost":900,"stock":10}
            """;

    @Test
    void catalogIsPublic() throws Exception {
        when(repository.findByActiveTrueOrderByPointsCostAsc())
                .thenReturn(List.of(new Reward("COFFEE-01", "Café", "", 150, 10, null)));

        mvc.perform(get("/api/v1/rewards"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Café"));
    }

    @Test
    void onlyAdminCreatesRewards() throws Exception {
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        mvc.perform(post("/api/v1/rewards").contentType(MediaType.APPLICATION_JSON).content(NEW_REWARD)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_customer"))))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/v1/rewards").contentType(MediaType.APPLICATION_JSON).content(NEW_REWARD)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_admin"))))
                .andExpect(status().isCreated());
    }
}
