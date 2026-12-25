# roadmap-service

Cœur du produit : projets, feuille de route, progression. **Service de référence** : les autres services peuvent copier ses patrons (entités, DTO, erreurs, Feign, événements, tests).

| | |
|---|---|
| Port | 8082 |
| Nom Eureka | `roadmap-service` |
| Base de données | MySQL 8.4 `roadmap_db` (conteneur `mysql`, port hôte 3307) |
| Responsable | Badis Beji |
| Contrat d'API | [`openapi.yaml`](openapi.yaml) (à ouvrir dans https://editor.swagger.io) |

## Routes
- `POST /api/projects`, `GET /api/projects`, `GET /api/projects/{id}` : créer, lister, lire.
- `PUT /api/projects/{id}` : modifier nom, secteur, activité, région, type, statut juridique.
- `DELETE /api/projects/{id}` (204) : supprime le projet et ses étapes, puis publie `ProjectDeleted`.
- `POST /api/projects/{id}/roadmap/regenerate` : recalcule le plan après une modification (voir plus bas).
- `GET /api/projects/{id}/roadmap`, `GET /api/projects/{id}/steps?status=`, `PATCH /api/steps/{id}/status`, `GET /api/projects/{id}/dashboard`.

## Un plan adapté au projet
Le secteur est **libre** (le front propose des suggestions) et l'activité se décrit en une phrase. `RoadmapPlanner` (`service/plan`) construit le plan en cinq phases : `CADRAGE`, `CREATION`, `OBLIGATIONS`, `LANCEMENT`, `CROISSANCE`. Chaque étape porte un `code` stable, des détails (« à faire »), l'organisme, un délai indicatif, un lien officiel et ses prérequis (codes d'autres étapes) : le front en tire le graphe.

- **Statut juridique** (`legalForm`) : `AUTO_ENTREPRENEUR` ou `ENTREPRISE_INDIVIDUELLE` pour un projet `INDIVIDUEL` ; `SUARL` ou `SARL` pour `SOCIETE` et `STARTUP`. Une combinaison incompatible donne 400. Sans choix, le parcours le plus courant est pris (entreprise individuelle ou SARL).
- **Parcours tunisiens** : auto-entrepreneur (registre national, plafond de chiffre d'affaires, déclarations trimestrielles, CNSS forfaitaire) ; entreprise individuelle (déclaration d'existence et patente, RNE, CNSS, régime fiscal) ; société (certificat de dénomination, statuts, capital bloqué, enregistrement, déclaration d'existence, RNE, JORT, CNSS employeur, comptabilité) ; startup (label Startup Act, avantages).
- **Secteur** : `SectorFamily` reconnaît 11 familles par mots-clés dans le nom, le secteur et l'activité (au plus deux, et une famille citée bien moins que la principale est écartée : « café pour les touristes » reste de la restauration). Chaque famille ajoute ses étapes (autorisations, hygiène, coût matière, contrats, assurance…). Sans famille reconnue, une étape générique « vérifier si l'activité est réglementée » est ajoutée.
- **Catalogue legal** : les démarches de legal-service sont rattachées à l'étape correspondante (ex. « RNE ») avec leurs pièces ; une démarche sans correspondance devient une étape `LEGAL_PROC_<id>`.
- **Prudence** : montants, délais et pièces viennent de sources publiques et peuvent changer. Les étapes concernées ont `toVerify = true` et le front affiche « à confirmer auprès de l'administration ».

**Recalcul** : après une modification, `regenerate` compare les codes. Les nouvelles étapes sont ajoutées, celles devenues inutiles sont retirées si elles sont encore `TODO`, et les étapes commencées ou terminées sont gardées avec leur statut. La réponse donne `added`, `removed`, `kept`.

## Interactions
- **Appelle** (synchrone, OpenFeign + Eureka, JWT propagé) :
  - `legal-service` `GET /api/procedures?projectType=` à la création et au recalcul. Si legal est indisponible, le plan est créé sans le rattachement au catalogue.
  - `finance-service` `GET /api/projects/{id}/summary` pour le tableau de bord. Si finance est indisponible, `financeAvailable` vaut `false` et `finance` est `null`.
- **Consomme** (asynchrone, RabbitMQ, file `roadmap-service.queue`) :
  - `ProcedureCompleted {projectId, procedureId}` : l'étape liée à cette démarche passe à `DONE`.
  - `InvoiceIssued {projectId, invoiceId}` : l'étape `L_FACTURE` passe à `DONE`.
  - `CampaignLaunched {projectId, campaignId}` : l'étape `L_CAMPAGNE` passe à `DONE`.
  - Traitement **idempotent** (table `processed_events`) ; un message mal formé ou un projet inconnu est ignoré et journalisé.
- **Publie** : `ProjectDeleted {projectId, ownerId}` après la suppression validée en base, pour que chaque service efface ses données liées.
- **Est appelé par** : marketing-service et supplier-service (`GET /api/projects/{id}`).

## Règles métier
- Un projet appartient à l'utilisateur du JWT (`ownerId` = `sub` Keycloak). Un autre utilisateur reçoit **403** ; un `ADMIN` peut tout lire ; un projet inconnu donne **404**.
- Progression = étapes `DONE` / total, arrondie en pourcentage.
- Erreurs en `application/problem+json`.

## Lancer
Voir le `README.md` à la racine. En conteneurs : `docker compose --profile apps up -d --build --wait`.

`mvn test` (23 tests : API et planificateur) passe sans MySQL, Eureka, Keycloak ni RabbitMQ.

## État
Testé automatiquement et de bout en bout via la Gateway avec Keycloak, MySQL, Eureka et RabbitMQ : création (café en SARL, graphiste auto-entrepreneur, startup de livraison), refus d'un statut incompatible, modification, recalcul qui garde les statuts, suppression et publication de `ProjectDeleted`.
