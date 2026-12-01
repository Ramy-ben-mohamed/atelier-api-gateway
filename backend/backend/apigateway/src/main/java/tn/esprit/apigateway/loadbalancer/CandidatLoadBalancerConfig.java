package tn.esprit.apigateway.loadbalancer;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.context.annotation.Configuration;

/**
 * Partie 3 - Question 3 : stratégie Random appliquée UNIQUEMENT au service "candidat".
 * Les autres services (ex. "job") gardent la stratégie par défaut (Round Robin).
 * Activée par la propriété candidat.loadbalancer.random=true (false par défaut, pour observer
 * d'abord l'algorithme par défaut à la question 2.b).
 *
 * Différence avec le squelette de l'énoncé : la configuration référencée par @LoadBalancerClient
 * (RandomLoadBalancerConfig) est volontairement une classe SANS @Configuration et séparée de celle-ci.
 * Sinon le component scan l'enregistrerait dans le contexte principal et le RandomLoadBalancer
 * s'appliquerait à tous les services (et la propriété loadbalancer.client.name y serait nulle).
 */
@Configuration
@ConditionalOnProperty(name = "candidat.loadbalancer.random", havingValue = "true")
@LoadBalancerClient(name = "candidat", configuration = RandomLoadBalancerConfig.class)
public class CandidatLoadBalancerConfig {
}
