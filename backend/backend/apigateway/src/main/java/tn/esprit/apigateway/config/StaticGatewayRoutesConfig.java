package tn.esprit.apigateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Partie 2 - Méthode 1 : configuration STATIQUE par classe Java.
 * La Gateway pointe directement vers l'adresse du microservice, sans passer par Eureka.
 *
 * Activation : --spring.profiles.active=static,static-java
 *
 * NB : dans ce projet, Candidat écoute sur 8081 et Job sur 8082 (l'énoncé a les ports inversés).
 * stripPrefix(1) retire le préfixe de la Gateway : /candidat/mic1/candidates/1 -> /mic1/candidates/1
 */
@Configuration
@Profile("static-java")
public class StaticGatewayRoutesConfig {

    @Bean
    public RouteLocator gatewayRoutes(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("Candidat", r -> r.path("/candidat/**")
                        .filters(f -> f.stripPrefix(1))
                        .uri("http://localhost:8081"))
                .route("Job", r -> r.path("/jobs/**")
                        .filters(f -> f.stripPrefix(1))
                        .uri("http://localhost:8082"))
                .build();
    }
}
