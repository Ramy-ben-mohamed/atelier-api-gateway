package tn.esprit.apigateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Partie 3 - Méthode 1 : configuration DYNAMIQUE par classe Java.
 * "lb://candidat" : la Gateway demande à Eureka les instances du service "candidat"
 * puis Spring Cloud LoadBalancer en choisit une.
 *
 * Activation : --spring.profiles.active=java-config
 * (dans ce profil, les routes de application.properties sont désactivées, voir application-java-config.properties)
 */
@Configuration
@Profile("java-config")
public class GatewayRoutesConfig {

    @Bean
    public RouteLocator gatewayRoutes(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("Candidat", r -> r.path("/candidat/**")
                        .filters(f -> f.stripPrefix(1))
                        .uri("lb://candidat"))
                .route("Job", r -> r.path("/jobs/**")
                        .filters(f -> f.stripPrefix(1))
                        .uri("lb://job"))
                .build();
    }
}
