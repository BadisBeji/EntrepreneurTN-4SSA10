# legal-service

Catalogue des démarches légales et administratives, documents requis et suivi par projet.

| | |
|---|---|
| Port | 8083 |
| Base de données | MySQL – `legal_db` (XAMPP en local, conteneur `mysql` en Docker) |
| Responsable | Yakine Sehli |
| Contrat d'API | [`openapi.yaml`](openapi.yaml) (à ouvrir dans https://editor.swagger.io) |
| Package | `com.entrepreneurtn.legal` |

## Interactions
- **Synchrone (appelé par)** : `roadmap-service` → `GET /api/procedures?projectType=SOCIETE` pour générer les étapes légales d'un projet.
- **Synchrone (appelle)** : `roadmap-service` → `GET /api/projects/{id}` via OpenFeign (`RoadmapClient`, nom Eureka `roadmap-service`, JWT de l'appelant propagé par `FeignAuthConfig`) avant de créer un suivi ou de lister les suivis d'un projet. Projet absent ou appartenant à un autre utilisateur → **404** (on ne révèle pas son existence) ; roadmap indisponible → **503**.
- **Asynchrone (publie)** : `ProcedureCompleted {projectId, procedureId, completedAt}` sur l'exchange `entrepreneurtn.events` (routing key `ProcedureCompleted`) quand un suivi passe à `COMPLETED`. L'événement est publié **après** le commit en base ; un RabbitMQ indisponible ne fait pas échouer le changement de statut.
- **Asynchrone (consomme)** : `ProjectDeleted {projectId, ownerId}` publié par `roadmap-service` dans la file durable `legal-service.queue` : les suivis du projet supprimé sont effacés (`deleteByProjectId`). Supprimer deux fois ne change rien (idempotent).

## Routes
| Méthode | Chemin | Rôle | Remarque |
|---|---|---|---|
| GET | `/api/procedures?projectType=` | authentifié | catalogue, filtre optionnel (INDIVIDUEL, SOCIETE, STARTUP) |
| GET | `/api/procedures/{id}` | authentifié | démarche + documents requis |
| POST | `/api/procedures` | **ADMIN** | 201 + `Location`, 409 si la démarche existe déjà pour ce type |
| GET | `/api/trackings?projectId=` | propriétaire du projet ou ADMIN | suivis du projet ; 404 projet inconnu ou d'un autre, 503 roadmap indisponible |
| POST | `/api/trackings` | authentifié | 201, statut `IN_PROGRESS` ; 404 projet (ou démarche) inconnu, 409 si déjà suivie, 503 roadmap indisponible |
| PATCH | `/api/trackings/{id}/status` | propriétaire ou ADMIN | `COMPLETED` publie `ProcedureCompleted` ; 403 sinon |

Le propriétaire d'un suivi est le `sub` du JWT (`ownerId`, `VARCHAR(36)`), jamais une valeur du corps de la requête.
L'accès au projet est vérifié auprès de roadmap-service avec le jeton de l'appelant : un utilisateur ne peut ni suivre ni lister les suivis du projet d'un autre.

## Démarrer
### Avec Docker (profil `legal`)
1. À la racine : `docker compose --profile apps --profile legal up -d --build --wait --wait-timeout 300`.
2. Le conteneur `legal-service` est `healthy` (`docker compose ps`), UP dans Eureka (http://localhost:8761) ; le bloc Compose fournit
   l'URL MySQL, les identifiants, Eureka, RabbitMQ, `MESSAGING_ENABLED=true` et les adresses Keycloak.
3. Swagger via la Gateway : http://localhost:8888/swagger-ui.html.

### En local (IntelliJ / Maven)
1. XAMPP : MySQL démarré (`legal_db` est créée automatiquement).
2. `docker compose up -d` à la racine (Keycloak + RabbitMQ).
3. Eureka puis `mvn spring-boot:run` ; pour publier et consommer les événements, relancer avec
   `MESSAGING_ENABLED=true` (PowerShell : `$env:MESSAGING_ENABLED="true"; mvn spring-boot:run`).
4. Au premier démarrage, un catalogue de 8 démarches tunisiennes (RNE, JORF, DGI, CNSS, Startup Act) est inséré
   si la table est vide. Pour le désactiver : `APP_SEED_ENABLED=false`.
5. Swagger via la Gateway : http://localhost:8888/swagger-ui.html (token Keycloak dans `Backend/keycloak/README.md`),
   ou en direct : http://localhost:8083/swagger-ui.html.

## Essai manuel (Postman / Swagger)
1. `GET /api/procedures?projectType=SOCIETE` → liste des démarches (appel utilisé par roadmap-service).
2. `POST /api/trackings` `{"projectId": 1, "procedureId": 1}` → suivi `IN_PROGRESS` (si le projet 1 appartient à l'appelant).
3. `GET /api/trackings?projectId=1` → suivis du projet (après rechargement de l'écran Juridique).
4. `PATCH /api/trackings/{id}/status` `{"status": "COMPLETED"}` → suivi `COMPLETED` + `ProcedureCompleted`
   visible dans la file `roadmap-service.queue` (console RabbitMQ http://localhost:15672).
5. Rejouer le même `PATCH` ne publie pas un second événement (idempotence du statut).
6. Supprimer le projet depuis le front (ou l'API roadmap) → `ProjectDeleted` est consommé par `legal-service.queue`
   et les suivis du projet disparaissent de `legal_db`.

## Tests
`mvn test` passe sans MySQL, Eureka, Keycloak, RabbitMQ ni roadmap-service (H2 en mémoire, JWT simulé,
`EventPublisher` et `RoadmapClient` mockés) : 29 tests couvrant création 201, validation 400 `problem+json`,
401 sans token, 404 ressource inconnue, 403 rôle/propriétaire, 409 doublons, filtre par type de projet,
publication de `ProcedureCompleted` (une seule fois), accès au projet (404 / 503), liste des suivis
et suppression idempotente sur `ProjectDeleted`.
