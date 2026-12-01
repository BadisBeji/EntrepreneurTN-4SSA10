# marketing-service

Veille concurrentielle et campagnes marketing.

| | |
|---|---|
| Port | 8085 |
| Base de données | MySQL (phpMyAdmin) – marketing_db (budget DECIMAL(12,3)) |
| Responsable | Ilyes Anene |
| Contrat d'API | [`openapi.yaml`](openapi.yaml) (à ouvrir dans https://editor.swagger.io) |

## Interactions
- **Publie** (asynchrone) : `CampaignLaunched {projectId, campaignId, launchedAt}` quand une campagne passe à `ACTIVE`
- **Appelle** (synchrone, OpenFeign) : `roadmap-service` `GET /api/projects/{id}` pour vérifier que le projet existe avant de créer une campagne (proposition de Badis pour que chaque service ait un appel synchrone : voir `AGENTS.md`, section 5)

## Démarrage local

Démarrer MySQL, Keycloak, RabbitMQ, Eureka et roadmap-service selon le guide à la racine, puis lancer `MESSAGING_ENABLED=true mvn spring-boot:run` dans ce dossier. Le service utilise `marketing_db` et s'enregistre auprès d'Eureka sur le port 8085. Les requêtes authentifiées passent par le portail Swagger de la Gateway sur le port 8888.

roadmap-service vérifie l'accès au projet avec le JWT de la requête. Une campagne commence en `DRAFT`, puis peut passer à `ACTIVE` et à `DONE`. Réappliquer le statut courant réussit sans créer un autre événement.

Avec la messagerie activée, l'activation et l'événement en attente sont enregistrés dans la même transaction. Le service publie ensuite sur `entrepreneurtn.events` et réessaie si RabbitMQ ne confirme pas la publication. Une nouvelle tentative conserve le même identifiant d'événement.

`mvn test` utilise H2, un JWT simulé et un client Roadmap simulé.
