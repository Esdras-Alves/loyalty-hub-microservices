package com.loyaltyhub.gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Sobe um "microsserviço" falso (HttpServer do JDK) e verifica roteamento,
 * segurança, propagação de headers e fallback do circuit breaker.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class GatewayRoutingTest {

    private static HttpServer downstream;
    private static final Map<String, HttpHeaders> received = new ConcurrentHashMap<>();

    @Autowired
    private WebTestClient client;

    @LocalServerPort
    private int port;

    @MockitoBean
    private ReactiveJwtDecoder jwtDecoder;

    @BeforeAll
    static void startDownstream() throws IOException {
        downstream = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        downstream.createContext("/", exchange -> {
            HttpHeaders headers = new HttpHeaders();
            exchange.getRequestHeaders().forEach(headers::addAll);
            received.put(exchange.getRequestURI().getPath(), headers);
            byte[] body = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            // Os serviços reais também devolvem o correlation id; o cliente deve receber um só
            exchange.getResponseHeaders().add("X-Correlation-Id", headers.getFirst("X-Correlation-Id"));
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        downstream.start();
    }

    @AfterAll
    static void stopDownstream() {
        downstream.stop(0);
    }

    @DynamicPropertySource
    static void routes(DynamicPropertyRegistry registry) {
        String url = "http://localhost:" + downstream.getAddress().getPort();
        registry.add("loyalty.services.accrual-url", () -> url);
        registry.add("loyalty.services.ledger-url", () -> url);
        registry.add("loyalty.services.rewards-url", () -> url);
        registry.add("loyalty.services.bff-url", () -> url);
        // Porta sem nada escutando: simula o serviço fora do ar
        registry.add("loyalty.services.notification-url", () -> "http://localhost:1");
    }

    @BeforeEach
    void setUp() {
        received.clear();
        Jwt jwt = Jwt.withTokenValue("valid-token").header("alg", "RS256").subject("ana")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
        when(jwtDecoder.decode(anyString())).thenReturn(Mono.just(jwt));
    }

    @Test
    void protectedRouteRequiresToken() {
        client.get().uri("/api/v1/accounts/ana").exchange().expectStatus().isUnauthorized();
        assertThat(received).isEmpty();
    }

    @Test
    void catalogIsPublicAndGetsCorrelationId() {
        client.get().uri("/api/v1/rewards").exchange()
                .expectStatus().isOk()
                .expectHeader().exists("X-Correlation-Id");

        assertThat(received.get("/api/v1/rewards").getFirst("X-Correlation-Id")).isNotBlank();
    }

    @Test
    void authenticatedRequestIsRoutedWithTokenAndCorrelationId() {
        client.get().uri("/api/v1/accounts/ana")
                .header(HttpHeaders.AUTHORIZATION, "Bearer valid-token")
                .header("X-Correlation-Id", "support-ticket-42")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-Correlation-Id", "support-ticket-42");

        HttpHeaders forwarded = received.get("/api/v1/accounts/ana");
        assertThat(forwarded.getFirst(HttpHeaders.AUTHORIZATION)).isEqualTo("Bearer valid-token");
        assertThat(forwarded.getFirst("X-Correlation-Id")).isEqualTo("support-ticket-42");
    }

    @Test
    void bffRoutesAreForwarded() {
        client.get().uri("/bff/me/dashboard").header(HttpHeaders.AUTHORIZATION, "Bearer valid-token")
                .exchange().expectStatus().isOk();

        assertThat(received).containsKey("/bff/me/dashboard");
    }

    @Test
    void unavailableServiceReturnsProblemDetail() {
        client.get().uri("/api/v1/notifications?customerId=ana")
                .header(HttpHeaders.AUTHORIZATION, "Bearer valid-token")
                .exchange()
                .expectStatus().isEqualTo(503)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Serviço indisponível")
                .jsonPath("$.service").isEqualTo("notification");
    }

    @Test
    void corsPreflightFromFrontendIsAllowed() throws Exception {
        // Cliente HTTP do JDK: simula exatamente o preflight que o navegador envia
        HttpRequest preflight = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/accounts/ana"))
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "authorization")
                .build();

        HttpResponse<Void> response = HttpClient.newHttpClient().send(preflight, HttpResponse.BodyHandlers.discarding());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Access-Control-Allow-Origin")).contains("http://localhost:5173");
        assertThat(received).isEmpty();
    }
}
