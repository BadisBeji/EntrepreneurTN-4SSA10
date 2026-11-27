# roadmap-service

Cœur du produit : projets, feuille de route, progression. **Service de référence** : les autres services peuvent copier ses patrons (entités, DTO, erreurs, Feign, événements, tests).

| | |
|---|---|
| Port | 8082 |
| Nom Eureka | `roadmap-service` |
| Base de données | MySQL (phpMyAdmin) – `roadmap_db` (créée au démarrage) |
| Responsable | Badis Beji |
| Contrat d'API | [`openapi.yaml`](openapi.yaml) (à ouvrir dans https://editor.swagger.io) |

## Interactions
- **Appelle** (synchrone, OpenFeign + Eureka, JWT propagé) :
  - `legal-service` `GET /api/procedures?projectType=` à la création d'un projet : une étape `LEGAL` par démarche du catalogue (`refId` = id de la démarche). Si legal est indisponible, le projet est créé quand même, sans étapes légales.
  - `finance-service` `GET /api/projects/{id}/summary` pour le tableau de bord. Si finance est indisponible, `financeAvailable` vaut `false` et `finance` est `null`.
- **Consomme** (asynchrone, RabbitMQ, file `roadmap-service.queue`) :
  - `ProcedureCompleted {projectId, procedureId}` : l'étape `LEGAL` de cette démarche passe à `DONE`
  - `InvoiceIssued {projectId, invoiceId}` : la première étape `FINANCE` non terminée passe à `DONE`
  - `CampaignLaunched {projectId, campaignId}` : la première étape `MARKETING` non terminée passe à `DONE`
  - Traitement **idempotent** (table `processed_events`) ; un message mal formé ou un projet inconnu est ignoré et journalisé, jamais relancé en boucle.
- **Est appelé par** : marketing-service et supplier-service (`GET /api/projects/{id}`, pour vérifier que le projet existe).

## Règles métier
- Un projet appartient à l'utilisateur du JWT (`ownerId` = `sub` Keycloak, un UUID). Un autre utilisateur reçoit **403** ; un `ADMIN` peut tout lire ; un projet inconnu donne **404**.
- Feuille de route générée à la création : étapes `LEGAL` (catalogue legal), puis `FINANCE` (capital initial, première facture), puis `MARKETING` (première campagne).
- Progression = étapes `DONE` / total, arrondie en pourcentage.
- Erreurs en `application/problem+json`.

## Lancer
Voir le `README.md` à la racine (ordre de démarrage). Résumé : MySQL, `docker compose up -d`, Eureka, puis `mvn spring-boot:run` ici (sans RabbitMQ : `MESSAGING_ENABLED=false`).

`mvn test` (14 tests) passe sans MySQL, Eureka, Keycloak ni RabbitMQ.

## État
Implémenté et testé : tests automatiques (H2, Feign simulé, JWT simulé) et vérification réelle via la Gateway avec Keycloak, Eureka et RabbitMQ (création, repli quand legal est absent, événements consommés, rejeu sans effet, tableau de bord dégradé). **Pas encore testé avec MySQL** (absent de ce poste) ni avec les vrais legal-service et finance-service (pas encore écrits) : seuls leurs contrats `openapi.yaml` ont servi de référence.
