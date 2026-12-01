# legal-service

Catalogue des démarches légales et administratives, documents requis et suivi par projet.

| | |
|---|---|
| Port | 8083 |
| Base de données | MySQL (phpMyAdmin) – legal_db |
| Responsable | Yakine Sehli |
| Contrat d'API | [`openapi.yaml`](openapi.yaml) (à ouvrir dans https://editor.swagger.io) |
| Package | `com.entrepreneurtn.legal` |

## Interactions
- **Synchrone (appelé par)** : `roadmap-service` → `GET /api/procedures?projectType=SOCIETE` pour générer les étapes légales d'un projet.
- **Asynchrone (publie)** : `ProcedureCompleted {projectId, procedureId, completedAt}` sur l'exchange `entrepreneurtn.events` (routing key `ProcedureCompleted`) quand un suivi passe à `COMPLETED`. L'événement est publié **après** le commit en base ; un RabbitMQ indisponible ne fait pas échouer le changement de statut.

## Routes
| Méthode | Chemin | Rôle | Remarque |
|---|---|---|---|
| GET | `/api/procedures?projectType=` | authentifié | catalogue, filtre optionnel (INDIVIDUEL, SOCIETE, STARTUP) |
| GET | `/api/procedures/{id}` | authentifié | démarche + documents requis |
| POST | `/api/procedures` | **ADMIN** | 201 + `Location`, 409 si la démarche existe déjà pour ce type |
| POST | `/api/trackings` | authentifié | 201, statut `IN_PROGRESS`, 404 démarche inconnue, 409 si déjà suivie |
| PATCH | `/api/trackings/{id}/status` | propriétaire ou ADMIN | `COMPLETED` publie `ProcedureCompleted` ; 403 sinon |

Le propriétaire d'un suivi est le `sub` du JWT (`ownerId`, `VARCHAR(36)`), jamais une valeur du corps de la requête.

## Démarrer
1. XAMPP : MySQL démarré (`legal_db` est créée automatiquement).
2. `docker compose up -d` à la racine (Keycloak + RabbitMQ).
3. `mvn spring-boot:run` puis, pour publier les événements, relancer avec `MESSAGING_ENABLED=true`
   (PowerShell : `$env:MESSAGING_ENABLED="true"; mvn spring-boot:run`).
4. Au premier démarrage, un catalogue de 8 démarches tunisiennes (RNE, JORF, DGI, CNSS, Startup Act) est inséré
   si la table est vide. Pour le désactiver : `APP_SEED_ENABLED=false`.
5. Swagger via la Gateway : http://localhost:8888/swagger-ui.html (token Keycloak dans `Backend/keycloak/README.md`),
   ou en direct : http://localhost:8083/swagger-ui.html.

## Essai manuel (Postman / Swagger)
1. `GET /api/procedures?projectType=SOCIETE` → liste des démarches (appel utilisé par roadmap-service).
2. `POST /api/trackings` `{"projectId": 1, "procedureId": 1}` → suivi `IN_PROGRESS`.
3. `PATCH /api/trackings/{id}/status` `{"status": "COMPLETED"}` → suivi `COMPLETED` + `ProcedureCompleted`
   visible dans la file `roadmap-service.queue` (console RabbitMQ http://localhost:15672).
4. Rejouer le même `PATCH` ne publie pas un second événement (idempotence du statut).

## Tests
`mvn test` passe sans MySQL, Eureka, Keycloak ni RabbitMQ (H2 en mémoire, JWT simulé, `EventPublisher` mocké) :
création 201, validation 400 `problem+json`, 401 sans token, 404 ressource inconnue, 403 rôle/propriétaire,
409 doublons, filtre par type de projet et publication de `ProcedureCompleted` (une seule fois).
