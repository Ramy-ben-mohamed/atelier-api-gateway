# candidat microservice

Spring Boot 3.5 / Java 17 service exposing a REST API for **Candidate** and **Address**
(one-to-one: `candidate.address_id -> address.id`, unique), with H2 and Swagger.

## Run
```bash
mvn spring-boot:run
```
- Swagger UI: http://localhost:8081/swagger-ui.html
- OpenAPI JSON: http://localhost:8081/v3/api-docs
- H2 console: http://localhost:8081/h2 (user `Badia`, empty password; the JDBC URL is printed in the startup log
  because `spring.datasource.url` is commented out. Uncomment it or set `jdbc:h2:mem:candidat` for a fixed URL.)

## Endpoints
| Method | Path | Description |
|---|---|---|
| GET | /api/candidates | List candidates |
| GET | /api/candidates/{id} | Get one candidate |
| POST | /api/candidates | Create candidate (address optional, created with it) |
| PUT | /api/candidates/{id} | Update candidate (and its address if given) |
| DELETE | /api/candidates/{id} | Delete candidate and its address |
| PUT | /api/candidates/{id}/address/{addressId} | Link an existing address |
| DELETE | /api/candidates/{id}/address | Unlink the address (address is kept) |
| GET | /api/addresses | List addresses |
| GET | /api/addresses/{id} | Get one address |
| POST | /api/addresses | Create address |
| PUT | /api/addresses/{id} | Update address |
| DELETE | /api/addresses/{id} | Delete address (unlinked from its candidate first) |

Errors: 400 validation, 404 not found, 409 duplicate email / address already taken (RFC 7807 JSON).

## Example
```json
POST /api/candidates
{
  "firstname": "Badia",
  "lastname": "Abouhdid",
  "email": "badia@example.com",
  "address": { "street": "Avenue Habib Bourguiba", "houseNumber": "12", "zipCode": "1001" }
}
```

## Structure
```
com.awd.candidat
├── client       JobClient (client OpenFeign vers le micro-service Job)
├── config       OpenApiConfig (Swagger info)
├── controller   CandidateController, AddressController
├── dto          request/response records with validation + @Schema
├── entity       Candidate, Address (JPA)
├── exception    GlobalExceptionHandler, ResourceNotFoundException, ConflictException
├── mapper       CandidatMapper (entity <-> DTO)
├── repository   Spring Data JPA repositories
└── service      CandidateService, AddressService
```

Tests: `mvn test` (integration tests with MockMvc ; `JobFeignIntegrationTest` simule le service Job).

## Atelier OpenFeign : communication Candidat -> Job

Candidat appelle Job de façon **synchrone** avec un client Feign déclaratif (`client/JobClient`).

- Dépendance `spring-cloud-starter-openfeign` + `@EnableFeignClients` sur `CandidatApplication`.
- `@FeignClient(name = "job", url = "${job-service.url:}")` : avec `job-service.url` vide (défaut),
  Feign découvre Job **via Eureka** et Spring Cloud LoadBalancer. Pour l'appel direct de l'énoncé
  (sans Eureka) : `job-service.url=http://localhost:8082` et `eureka.client.enabled=false`.
- `dto/JobDTO` : `id`, `name`, `available` (sous-ensemble de `JobResponse`), non persisté.
- `Candidate.favoriteJobs` : `@ElementCollection Set<Long>` -> table `candidate_favorite_jobs`
  (seuls les identifiants sont stockés, les jobs restent dans le service Job).

| Scénario | Méthode | URL directe (8081) | Via la Gateway (8085) |
|---|---|---|---|
| 1 - liste des jobs | GET | `/mic1/candidates/jobs` | `/candidat/mic1/candidates/jobs` |
| 1 - job par id | GET | `/mic1/candidates/jobs/{id}` | `/candidat/mic1/candidates/jobs/{id}` |
| 2 - ajouter un favori | POST | `/mic1/candidates/{id}/favorite-jobs/{jobId}` | `/candidat/mic1/candidates/{id}/favorite-jobs/{jobId}` |
| 2 - lister les favoris | GET | `/mic1/candidates/{id}/favorite-jobs` | `/candidat/mic1/candidates/{id}/favorite-jobs` |

> L'énoncé utilise `/api/candidates` ; ce projet expose `/mic1/candidates`.

Réponses :
- `POST .../favorite-jobs/{jobId}` -> `200 Job saved as favorite successfully.` ; job inexistant -> `404 Job not found with ID: {jobId}` ;
  candidat inexistant -> 404. Ajouter deux fois le même job ne crée pas de doublon (`Set`).
- `GET .../jobs/{id}` avec un job inexistant -> 404 (`FeignException.NotFound` traduite par `GlobalExceptionHandler`).
- Service Job arrêté -> `503 Job service unavailable` au lieu d'une erreur 500.

Démarrage : Eureka (8761), Job (8082), Candidat (8081), puis éventuellement la Gateway (8085).
