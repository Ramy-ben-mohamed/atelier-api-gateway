package tn.esprit.apigateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Point d'entrée unique vers les microservices (Atelier n°6).
 *
 * Les routes sont définies selon le profil Spring actif :
 *  - (aucun profil)   : configuration dynamique via Eureka, dans application.properties (Partie 3 - méthode 2)
 *  - "java-config"    : configuration dynamique via une classe Java (Partie 3 - méthode 1), voir GatewayRoutesConfig
 *  - "static"         : configuration statique sans Eureka (Partie 2), voir application-static.properties
 *                       et StaticGatewayRoutesConfig
 */
@SpringBootApplication
@EnableDiscoveryClient
public class ApigatewayApplication {

	public static void main(String[] args) {
		SpringApplication.run(ApigatewayApplication.class, args);
	}

}
