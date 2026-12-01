# Atelier n°6 – Implémentation d'une API Gateway

Gateway : Spring Cloud Gateway **WebFlux** (Spring Boot 4.2 / Spring Cloud 2026.0) + Eureka, sur le port **8085**.

| Composant | Port | Nom Eureka | Préfixe Gateway | Exemple via Gateway |
|---|---|---|---|---|
| Eureka Server | 8761 | – | – | http://localhost:8761 |
| API Gateway | 8085 | `GATEWAY` | – | http://localhost:8085/swagger-ui.html |
| Candidat | 8081 | `CANDIDAT` | `/candidat/**` | http://localhost:8085/candidat/mic1/candidates/1 |
| Job | 8082 | `JOB` | `/jobs/**` | http://localhost:8085/jobs/api/jobs/1 |
| Candidature | 8084 (était 8085, en conflit avec la Gateway) | – | – | – |

> Dans ce projet, les ports sont **inversés par rapport à l'énoncé** (Candidat = 8081, Job = 8082) : les routes
> utilisent les vrais ports. Les contrôleurs exposent `/mic1/candidates` et `/api/jobs` ; la Gateway applique
> `StripPrefix=1`, donc `/candidat/mic1/candidates/1` est transmis à Candidat sous la forme `/mic1/candidates/1`.

## Ordre de démarrage

```powershell
cd eureka;      mvn spring-boot:run      # 1. Eureka        http://localhost:8761
cd candidat;    mvn spring-boot:run      # 2. Candidat (H2)
cd job;         mvn spring-boot:run      # 3. Job (nécessite MySQL sur 3306, base job_db)
cd apigateway;  mvn spring-boot:run      # 4. Gateway (profil "dynamic" par défaut)
```

Vérification (Partie 1) : http://localhost:8761 affiche `GATEWAY`, `CANDIDAT` et `JOB` en état UP.

## Partie 1 – Projet
- `pom.xml` : `spring-cloud-starter-gateway-server-webflux` (nouveau nom de `spring-cloud-starter-gateway`
  depuis Spring Cloud 2025) et `spring-cloud-starter-netflix-eureka-client`.
- `ApigatewayApplication` : `@EnableDiscoveryClient` (`@EnableEurekaClient` n'existe plus depuis Spring Cloud 2022).
- Eureka Server : ajout de `@EnableEurekaServer` + port 8761 ; Candidat et Job : dépendance Eureka Client.

## Parties 2 et 3 – Les 4 façons de définir les routes (profils Spring)

| Profil | Partie / méthode | Où | Commande |
|---|---|---|---|
| `dynamic` (défaut) | Partie 3 – méthode 2 (properties, `lb://`) | `application-dynamic.properties` | `mvn spring-boot:run` |
| `java-config` | Partie 3 – méthode 1 (classe Java, `lb://`) | `config/GatewayRoutesConfig` | `mvn spring-boot:run -Dspring-boot.run.profiles=java-config` |
| `static` | Partie 2 – méthode 2 (properties, `http://localhost:…`) | `application-static.properties` | `mvn spring-boot:run -Dspring-boot.run.profiles=static` |
| `static-java` | Partie 2 – méthode 1 (classe Java `RouteLocator`) | `config/StaticGatewayRoutesConfig` | `mvn spring-boot:run -Dspring-boot.run.profiles=static-java` |

Un profil à la fois : cela évite d'avoir deux routes concurrentes sur le même `Path`.
Les profils statiques désactivent Eureka (`eureka.client.enabled=false`).

> Avec Spring Cloud Gateway 4.3+/5.x, les propriétés s'écrivent
> `spring.cloud.gateway.server.webflux.routes[...]` (l'ancien `spring.cloud.gateway.routes[...]` de l'énoncé n'est plus lu).

Routes actives : http://localhost:8085/actuator/gateway/routes

## Partie 3 – Question 2.b : algorithme de load balancing par défaut

Lancer **deux instances** de Candidat (l'`instance-id` contient le port, elles apparaissent donc séparément dans Eureka) :

```powershell
cd candidat; mvn spring-boot:run
cd candidat; mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8091"
```

Puis envoyer plusieurs requêtes : `curl http://localhost:8085/candidat/mic1/candidates`.
En plus des logs DEBUG demandés (`org.springframework.cloud.gateway`, `reactor.netty.http.client`),
le filtre `SelectedInstanceLoggingFilter` écrit une ligne par requête :

```
[LB] GET /mic1/candidates -> service 'candidat' -> instance 172.24.64.1:8081
[LB] GET /mic1/candidates -> service 'candidat' -> instance 172.24.64.1:8091
[LB] GET /mic1/candidates -> service 'candidat' -> instance 172.24.64.1:8081
[LB] GET /mic1/candidates -> service 'candidat' -> instance 172.24.64.1:8091
[LB] GET /mic1/candidates -> service 'candidat' -> instance 172.24.64.1:8081
[LB] GET /mic1/candidates -> service 'candidat' -> instance 172.24.64.1:8091
```
(logs réellement obtenus : 8 requêtes, alternance stricte ; le chemin affiché est déjà sans le préfixe `/candidat`.)

**Réponse 2.b** : les instances sont choisies **à tour de rôle (alternance stricte 8081 → 8091 → 8081 …)** :
c'est l'algorithme **Round Robin** (`RoundRobinLoadBalancer`), stratégie par défaut de Spring Cloud LoadBalancer.

## Partie 3 – Question 3 : autres algorithmes et Random sur Candidat seulement

Algorithmes existants :
- **Round Robin** (défaut, `RoundRobinLoadBalancer`) : chaque instance à tour de rôle.
- **Random** (`RandomLoadBalancer`) : instance tirée au hasard.
- **Weighted** (`spring.cloud.loadbalancer.configurations=weighted`) : selon un poids par instance (métadonnée `weight`).
- **Zone preference** (`zone-preference`) : privilégie les instances de la même zone.
- **Same instance preference / Request-based sticky session** : renvoie vers la même instance que précédemment.
- **Health-check** (`health-check`) : n'utilise que les instances qui répondent à leur health check.
- Historiquement (Netflix Ribbon, abandonné) : Weighted Response Time, Zone Avoidance, Best Available, Retry.

Mise en œuvre (`loadbalancer/CandidatLoadBalancerConfig` + `loadbalancer/RandomLoadBalancerConfig`) :

```java
@Configuration
@ConditionalOnProperty(name = "candidat.loadbalancer.random", havingValue = "true")
@LoadBalancerClient(name = "candidat", configuration = RandomLoadBalancerConfig.class)
public class CandidatLoadBalancerConfig { }

public class RandomLoadBalancerConfig {          // volontairement SANS @Configuration
    @Bean
    public ReactorLoadBalancer<ServiceInstance> randomLoadBalancer(Environment environment,
                                                                   LoadBalancerClientFactory factory) {
        String name = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
        return new RandomLoadBalancer(factory.getLazyProvider(name, ServiceInstanceListSupplier.class), name);
    }
}
```

Pourquoi deux classes : si la classe passée à `configuration = …` porte `@Configuration` et se trouve dans le
package scanné (cas du squelette de l'énoncé), Spring l'enregistre aussi dans le contexte principal et le Random
s'appliquerait à **tous** les services. Ici il n'est chargé que dans le contexte enfant du client `candidat`.

Test : mettre `candidat.loadbalancer.random=true` dans `application.properties` (ou lancer avec
`"-Dspring-boot.run.arguments=--candidat.loadbalancer.random=true"`), relancer la Gateway, puis envoyer
une dizaine de requêtes. Résultat obtenu (12 requêtes par service, deux instances de chaque) :

```
candidat (Random)     : 8081 8081 8091 8081 8091 8091 8081 8081 8081 8081 8091 8081   -> ordre irrégulier
job      (Round Robin): 8092 8082 8092 8082 8092 8082 8092 8082 8092 8082 8092 8082   -> alternance stricte
```

## Partie 4 – Documentation et tests

- Candidat et Job : `springdoc-openapi-starter-webmvc-ui` 2.5.0 déjà présent, contrôleurs annotés
  (`@Tag`, `@Operation`, `@ApiResponse`). Ajout d'un serveur « Via API Gateway » dans `OpenApiConfig`
  pour que le bouton *Try it out* du portail unifié passe par la Gateway.
- Documentation par microservice : http://localhost:8081/swagger-ui.html, http://localhost:8082/swagger-ui.html
- **Portail unifié** : http://localhost:8085/swagger-ui.html (liste déroulante *Candidat* / *Job*,
  sources `/candidat/v3/api-docs` et `/jobs/v3/api-docs`). La Gateway utilise
  `springdoc-openapi-starter-webflux-ui` (WebFlux).
- **Postman** : `postman/Atelier_API_Gateway.postman_collection.json` – à importer dans Postman (*Import*),
  puis *Run collection*. Chaque requête passe par la Gateway et vérifie le statut (200/201) et le corps.

> ⚠️ Pour exécuter la collection, lancer **une seule instance** de Candidat : chaque instance a sa propre base H2
> en mémoire. Avec deux instances, le POST peut arriver sur 8081 et le GET suivant sur 8091 → 404
> (illustration concrète : le load balancing suppose des instances sans état ou une base partagée).

## Bonus – Circuit Breaker

Filtre CircuitBreaker ajouté **sur la route CANDIDAT elle-même** (dans l'énoncé, une seconde route avec le même
`Path` ne serait jamais atteinte), en **forme développée** :

```properties
spring.cloud.gateway.server.webflux.routes[0].filters[1].name=CircuitBreaker
spring.cloud.gateway.server.webflux.routes[0].filters[1].args.name=candidatCB
spring.cloud.gateway.server.webflux.routes[0].filters[1].args.fallbackUri=forward:/fallback/candidat
```

Le raccourci de l'énoncé (`CircuitBreaker=name=candidatCB,fallbackUri=…`) est mal lu par Gateway 5.x :
circuit nommé `"name=candidatCB"`, aucun fallback, et la réponse est un 504 Gateway Timeout.
Réglages Resilience4j : fenêtre de 5 appels, minimum 3, seuil 50 %, 15 s en état OPEN, timeout 3 s.

Test : arrêter Candidat, envoyer plusieurs requêtes → réponse de repli
`{"message":"Service Candidat temporairement indisponible","degraded":true}` (HTTP 503) ;
état visible sur http://localhost:8085/actuator/circuitbreakers (`candidatCB` : `CLOSED` → `OPEN`) et dans les logs
(`CircuitBreaker 'candidatCB' changed state from CLOSED to OPEN`). Vérifié : après 3 appels (2 en échec, 66 % > 50 %)
le circuit passe OPEN et les appels suivants reçoivent directement la réponse de repli.

## Captures
`docs/swagger-unifie-candidat.jpg` et `docs/swagger-unifie-job.jpg` : portail unifié http://localhost:8085/swagger-ui.html.

## Remarques sur le reste du projet
- Tests d'intégration corrigés : la méthode utilitaire `post(String,String)` masquait `MockMvcRequestBuilders.post`
  (renommée `create`) et les URL de Candidat sont alignées sur `/mic1/candidates` et `/mic1/addresses`.
  `mvn test` : Candidat 8/8, Job 7/7 (Eureka désactivé pendant les tests).
- Job nécessite MySQL (base `job_db`, script `database/job_db.sql`).
