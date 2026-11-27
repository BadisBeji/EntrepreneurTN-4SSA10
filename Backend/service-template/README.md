# service-template

Modèle de microservice prêt à copier. Il contient déjà : Eureka (client), JWT Keycloak (resource server, rôles), Swagger (« Try it out » via la Gateway), Actuator, MySQL (JPA), un exemple **synchrone** (OpenFeign) et un exemple **asynchrone** (RabbitMQ). Les tests passent sans MySQL, Eureka, Keycloak ni RabbitMQ (`mvn test`).

## Créer ton service (5 minutes)
1. Copier le dossier : `Backend/service-template` → `Backend/<ton>-service` (ex. `legal-service`). Supprimer `target/`.
2. Dans `pom.xml` : `artifactId` et `name` = nom du service.
3. Renommer le package `com.entrepreneurtn.template` → `com.entrepreneurtn.<service>` (ex. `legal`) et la classe `TemplateApplication`.
4. Dans `src/main/resources/application.properties` : `spring.application.name` (**doit être exactement** `roadmap-service`, `legal-service`, `finance-service`, `marketing-service` ou `supplier-service` : la Gateway route sur ce nom), `server.port`, nom de la base, `app.messaging.bindings` (événements que tu écoutes), `app.peer-service` (service que tu appelles).
5. Dans `src/test/resources/application.properties` : le même `spring.application.name` (ce fichier remplace celui de `main` pendant les tests).
6. Supprimer `TemplateController` quand ton propre contrôleur existe, et garder `config/`, `client/`, `messaging/`.
7. Mettre ton `openapi.yaml` à jour si une route change : c'est le contrat de l'équipe.

## Ports (ne pas en changer)
roadmap 8082 · legal 8083 · finance 8084 · marketing 8085 · supplier 8086 · template 8090.

## Sécurité
- Toutes les routes `/api/**` exigent un JWT. Un rôle précis : `@PreAuthorize("hasRole('ADMIN')")` (ajouter `@EnableMethodSecurity` sur `SecurityConfig`).
- Identité de l'utilisateur : `((Jwt) authentication.getPrincipal()).getSubject()` (voir `TemplateController.ping`). Utiliser ce `sub` comme `ownerId` de tes données.

## Synchrone (OpenFeign)
`client/PeerClient` : `@FeignClient(name = "<nom Eureka du service appelé>")`, une méthode par endpoint appelé. `FeignAuthConfig` transmet le JWT de la requête entrante. Essai : `GET /api/template/call-peer` (le template s'appelle lui-même par Eureka).

## Asynchrone (RabbitMQ)
- Démarrer RabbitMQ, puis lancer le service avec `MESSAGING_ENABLED=true`.
- Publier : `EventPublisher.publish(DomainEvent.of("ProcedureCompleted", "legal-service", Map.of(...)))`. La *routing key* est le `type` de l'événement.
- Recevoir : ajouter le type dans `app.messaging.bindings`, puis écrire ta logique dans `MessagingConfig.EventListener.onEvent` (le template ne fait que journaliser et mémoriser).
- Noms d'événements communs (ne pas les renommer) : `ProcedureCompleted`, `InvoiceIssued`, `CampaignLaunched`, `OrderConfirmed`.
- Essai : `POST /api/template/events` puis `GET /api/template/events` (liste des événements reçus).
