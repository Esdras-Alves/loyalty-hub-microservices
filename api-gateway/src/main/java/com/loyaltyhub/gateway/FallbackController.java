package com.loyaltyhub.gateway;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/**
 * Resposta quando o circuit breaker de um serviço está aberto ou a chamada estourou o tempo:
 * o cliente recebe um 503 claro em vez de esperar indefinidamente.
 */
@RestController
class FallbackController {

    @RequestMapping("/fallback/{service}")
    ResponseEntity<ProblemDetail> fallback(@PathVariable String service) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "O serviço '%s' está temporariamente indisponível. Tente novamente em instantes.".formatted(service));
        problem.setType(URI.create("https://loyaltyhub.dev/problems/service-unavailable"));
        problem.setTitle("Serviço indisponível");
        problem.setProperty("service", service);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(problem);
    }
}
