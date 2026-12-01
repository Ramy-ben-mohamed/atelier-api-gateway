package tn.esprit.apigateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * Bonus - Circuit Breaker : réponses de repli quand un microservice est indisponible.
 * @RequestMapping (et non @GetMapping) pour couvrir aussi POST/PUT/DELETE redirigés par le filtre.
 * L'énoncé renvoie 200 ; on renvoie ici 503 pour que le client sache que la réponse est dégradée.
 */
@RestController
public class FallbackController {

    @RequestMapping("/fallback/candidat")
    public Mono<ResponseEntity<Map<String, Object>>> candidatFallback() {
        return fallback("Service Candidat temporairement indisponible");
    }

    @RequestMapping("/fallback/job")
    public Mono<ResponseEntity<Map<String, Object>>> jobFallback() {
        return fallback("Service Job temporairement indisponible");
    }

    private Mono<ResponseEntity<Map<String, Object>>> fallback(String message) {
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("message", message, "degraded", true)));
    }
}
