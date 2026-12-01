# AGENTS.md : consignes pour coder un service EntrepreneurTN

Ce fichier est destiné aux agents IA (et aux humains) de l'équipe. Lis-le en entier avant de coder. Si une règle te bloque, ne la contourne pas : demande à Badis Beji (socle commun).

## 1. Contexte
Projet de l'unité **Architecture web distribuée** (ESPRIT, 4SSA10) : plateforme pour entrepreneurs tunisiens, en **microservices Spring Boot 3.5 / Java 17**. Tout tourne sur **une seule machine**, sans Kubernetes. Chaque membre développe **un seul service** ; le socle (Eureka, Gateway, Keycloak, RabbitMQ, user-service commun, modèle de service) est déjà fait et ne se modifie pas dans ta branche.

| Composant | Port | Remarque |
|---|---|---|
| api-gateway | **8888** | seule entrée pour les clients (Swagger, Postman, Angular) |
| eureka-server | 8761 | annuaire |
| Keycloak | 8180 | Docker ; realm `entrepreneurtn` |
| RabbitMQ | 5672 (console 15672) | Docker ; guest / guest |
| roadmap-service | 8082 | Badis |
| legal-service | 8083 | Yakine |
| finance-service | 8084 | Mohammed |
| marketing-service | 8085 | Ilyes |
| supplier-service | 8086 | Khaled |
| user-service (commun) | 8087 | toute l'équipe : inscription, connexion, profils, au-dessus de Keycloak (pas de base de données) |
| MySQL | 3306 | XAMPP ; root sans mot de passe ; une base par service (`<service>_db`, ex. `legal_db`) |

**Ports et noms ne changent pas** : la Gateway route sur `spring.application.name`, les autres membres comptent sur ces ports.

## 2. Démarrer ton service (ordre)
1. XAMPP : démarrer MySQL.
2. `docker compose up -d` (racine du dépôt, Docker Desktop lancé) : Keycloak (~1 min) et RabbitMQ.
3. `mvn spring-boot:run` dans `Backend/eureka-server`, puis dans ton service, puis dans `Backend/api-gateway`.
4. Swagger : http://localhost:8888/swagger-ui.html. Token : `Backend/keycloak/README.md`.

`mvn test` doit passer **sans** MySQL, Eureka, Keycloak ni RabbitMQ (H2, JWT simulé). Ne jamais le faire dépendre d'un composant démarré.

## 3. Créer ton service
1. Branche : `git checkout -b feature/<service>-<sujet>` depuis `main` (ex. `feature/legal-service-init`).
2. Copie `Backend/service-template` dans ton dossier existant `Backend/<service>/` (qui contient déjà `README.md` et `openapi.yaml` : **garde-les**, ne les écrase pas). Suis `Backend/service-template/README.md` (5 étapes : pom, package, `application.properties` de `main` **et** de `test`, supprimer `TemplateController`).
3. `spring.application.name` = exactement `<service>` (ex. `legal-service`). Port = celui du tableau.
4. Implémente **ce que dit ton `openapi.yaml`** (c'est le contrat de l'équipe). Si une route doit changer, modifie l'`openapi.yaml` dans le même commit et préviens l'équipe.
5. Pull Request vers `main`, relue par un autre membre. Pas de push direct sur `main` pour le code d'un service.

Gabarit de référence déjà complet et testé : `Backend/roadmap-service` (entités, DTO, erreurs, Feign, événements, tests). Copie ses patrons plutôt que d'en inventer.

## 4. Règles d'architecture (à respecter)
- **Chemins** : tous sous `/api/...`, exactement ceux de ton `openapi.yaml`. La Gateway les route déjà (`Backend/api-gateway/src/main/resources/routes.properties`) : si tu ajoutes un **nouveau préfixe**, ajoute-le à `routes.properties` (petite PR séparée sur le socle).
- **Jamais d'appel direct** à un autre service par son port (`localhost:8083`). Appel synchrone = **OpenFeign + nom Eureka** (`@FeignClient(name = "legal-service")`). Le JWT est propagé par `FeignAuthConfig` (copie-le dans ton service).
- **Une base par service.** Interdit de lire la base d'un autre service ou de partager des tables. Les autres services s'obtiennent par API ou par événement.
- **Sécurité** : toutes les routes `/api/**` exigent un JWT Keycloak (déjà dans `config/SecurityConfig`). Rôles : `ENTREPRENEUR`, `ADMIN`. Pour une route réservée : `@PreAuthorize("hasRole('ADMIN')")` + `@EnableMethodSecurity`.
- **Identité de l'utilisateur** : `jwt.getSubject()` est un **UUID (String)**, pas un entier. Un champ « propriétaire » est donc `String ownerId` (colonne `VARCHAR(36)`). *Le contrat de roadmap-service disait `integer`, il a été corrigé en `string`.* Ne jamais prendre l'identité dans le corps de la requête : toujours dans le JWT.
- **Erreurs** : réponses `application/problem+json` (RFC 7807, `ProblemDetail` de Spring) : 400 validation, 401/403 sécurité, 404 introuvable, 409 conflit, 503 service tiers indisponible. Un service tiers en panne ne doit pas faire une 500 : capture l'exception Feign et réponds 503, ou dégrade proprement.
- **Données** : DTO distincts des entités (pas d'entité JPA dans les contrôleurs), `@Valid` sur les requêtes, montants en `BigDecimal` (DECIMAL(12,3), dinar tunisien), dates en `Instant` (UTC).
- **Code** : packages `com.entrepreneurtn.<service>.{config,web,service,domain,client,messaging}`. Pas de secrets en dur (mots de passe de dev uniquement dans le compose et le realm).

## 5. Synchrone et asynchrone (chaque service doit avoir les deux)
Exigence du projet : **chaque service participe à au moins une interaction synchrone et une asynchrone**, testables depuis Swagger et Postman.

| Service | Synchrone | Asynchrone |
|---|---|---|
| roadmap | **appelle** legal (`GET /api/procedures?projectType=`) et finance (`GET /api/projects/{id}/summary`) | **consomme** `ProcedureCompleted`, `InvoiceIssued`, `CampaignLaunched` |
| legal | est appelé par roadmap | **publie** `ProcedureCompleted` |
| finance | est appelé par roadmap | **publie** `InvoiceIssued` ; **consomme** `OrderConfirmed` (crée une dépense `EXPENSE`) |
| marketing | **appelle** roadmap `GET /api/projects/{id}` (vérifie que le projet existe avant de créer une campagne) | **publie** `CampaignLaunched` |
| supplier | **appelle** roadmap `GET /api/projects/{id}` (même vérification) | **publie** `OrderConfirmed` |
| user (commun) | **appelle Keycloak** (login, refresh, création et lecture des comptes) ; est appelé par la Gateway et le frontend | **publie** `UserRegistered` (pas encore consommé) |

### Événements (RabbitMQ)
- Exchange topic **`entrepreneurtn.events`** ; **routing key = type de l'événement** ; une file par service `<service>.queue` (déclarée par `MessagingConfig` du modèle) ; messages JSON.
- Enveloppe (record `DomainEvent`) : `id`, `type`, `source`, `occurredAt`, `data`.
- Types et `data` (ne pas renommer) :

| type | publié par | `data` |
|---|---|---|
| `ProcedureCompleted` | legal-service | `projectId`, `procedureId`, `completedAt` |
| `InvoiceIssued` | finance-service | `projectId`, `invoiceId`, `issuedAt` |
| `CampaignLaunched` | marketing-service | `projectId`, `campaignId`, `launchedAt` |
| `OrderConfirmed` | supplier-service | `projectId`, `orderId`, `totalAmount`, `confirmedAt` |
| `UserRegistered` | user-service | `userId`, `email`, `registeredAt` (jamais de mot de passe) |

- Publier **après** l'enregistrement en base du changement de statut qui le déclenche, jamais avant.
- Consommer de façon **idempotente** (un même événement reçu deux fois ne doit pas casser les données).
- Chaque service garde sa propre copie de `DomainEvent` (le convertisseur JSON se base sur le type du `@RabbitListener`, pas sur la classe de l'émetteur).
- RabbitMQ doit tourner pour la messagerie : `MESSAGING_ENABLED=true` (défaut `false` dans le modèle ; `true` dans roadmap-service).

## 6. Tests attendus
- `mvn test` vert, sans infrastructure : H2 en mémoire, `@MockitoBean` sur les clients Feign, `jwt()` de `spring-security-test` pour le token.
- Au minimum : création (201), validation (400), absence de token (401), ressource inconnue (404), et une règle métier propre à ton service.
- **Piège** : `src/test/resources/application.properties` **remplace** celui de `main` pendant les tests : il doit contenir `spring.application.name` et tout ce que ton code lit.
- Parcours manuel à faire avant ta PR : token Keycloak → Swagger (`Authorize`) → requête via la Gateway → événement visible dans la console RabbitMQ (http://localhost:15672).

## 7. Git
- `main` = stable (le socle y est). `develop` n'est pas utilisé tant qu'il n'y a pas besoin.
- Branches `feature/<service>-<sujet>`, commits en français ou anglais clairs, une PR par fonctionnalité.
- Ne jamais committer : `target/`, `.env`, `application-local.properties`, `node_modules/`.
- Si deux membres touchent le même fichier du socle, merger `main` dans ta branche avant la PR.

## 8. Pièges connus
- Port pris sur le poste de Badis : 8080 (Oracle) et 8081 (Apache) : c'est pourquoi la Gateway est sur 8888.
- Keycloak met ~1 minute à démarrer ; un `401` juste après `docker compose up` peut venir de là.
- Eureka : un service met ~30 s à apparaître UP ; la Gateway renvoie 503 avant (`lb://` sans instance).
- Les documents `Documentation/` (schéma, dossier technique, présentation) parlent encore d'un `auth-service` : il est remplacé par **user-service** (microservice commun, au-dessus de Keycloak). Le schéma, le dossier technique et la présentation sont à mettre à jour.
- **Inscription et connexion** : `POST /api/auth/register` et `POST /api/auth/login` (user-service) sont publics. Tout nouveau compte est `ENTREPRENEUR`. Pour tester, on peut se connecter avec ces routes plutôt qu'avec Postman : le `accessToken` renvoyé s'utilise tel quel dans **Authorize**.
