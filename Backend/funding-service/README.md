# funding-service

Aides et financements : aider l'entrepreneur à **trouver comment financer son projet** et à suivre ses candidatures.

| | |
|---|---|
| Port | 8088 |
| Nom Eureka | `funding-service` |
| Base de données | MySQL 8.4 `funding_db` (conteneur `mysql`, port hôte 3307 ; montants DECIMAL(12,3)) |
| Responsable | Abdelkader |
| Contrat d'API | [`openapi.yaml`](openapi.yaml) (à ouvrir dans https://editor.swagger.io) |
| Plan de travail | [`Documentation/Plan-equipe/05_funding_Abdelkader.md`](../../Documentation/Plan-equipe/05_funding_Abdelkader.md) |

## Le domaine
En Tunisie, un porteur de projet peut obtenir des financements très différents :
- prêts de la **BTS** (Banque Tunisienne de Solidarité) ;
- accompagnement et cofinancement de la **BFPME** ;
- microcrédits (associations de microfinance comme Enda Tamweel) ;
- avantages du **Startup Act** pour les startups labellisées ;
- fonds d'investissement (capital, par exemple Smart Capital).

Le service propose :
1. un **catalogue de programmes** : organisme, nature (`GRANT`, `LOAN`, `MICROCREDIT`, `EQUITY`, `GUARANTEE`), montants minimum et maximum, types de projet éligibles (`INDIVIDUEL`, `SOCIETE`, `STARTUP`), lien officiel, et l'indication « à confirmer auprès de l'organisme » ;
2. la liste des **programmes compatibles** avec un projet, selon son type lu chez roadmap ;
3. le **suivi des candidatures** : `DRAFT → SUBMITTED → ACCEPTED | REJECTED`, et retrait possible (`WITHDRAWN`) tant que la décision n'est pas prise.

## Routes
| Méthode | Route | Rôle |
|---|---|---|
| GET | `/api/funding-programs?projectType=&kind=` | catalogue filtré |
| POST | `/api/funding-programs` | ajouter un programme (ADMIN) |
| GET | `/api/funding-programs/{id}` | un programme |
| GET | `/api/projects/{id}/funding-eligibility` | programmes compatibles avec le projet (appel à roadmap) |
| POST | `/api/funding-applications` | créer une candidature (DRAFT) |
| GET | `/api/funding-applications/{id}` | une candidature |
| GET | `/api/projects/{id}/funding-applications?status=` | candidatures d'un projet |
| PATCH | `/api/funding-applications/{id}/status` | changer le statut (ACCEPTED publie `FundingGranted`) |

## Interactions
- **Appelle** (synchrone, OpenFeign + Eureka, JWT propagé) : `roadmap-service` `GET /api/projects/{id}`.
  - Il lit le type du projet (pour l'éligibilité) et vérifie que le projet appartient à l'utilisateur avant toute création.
  - roadmap répond 403 ou 404 : le service répond **404**. roadmap est arrêté : le service répond **503**.
- **Publie** (asynchrone, RabbitMQ) : `FundingGranted {projectId, applicationId, programId, grantedAmount, grantedAt}` quand une candidature passe à `ACCEPTED`, **après** l'enregistrement en base.
- **Consomme** (asynchrone, file `funding-service.queue`) : `ProjectDeleted {projectId, ownerId}`. Il supprime alors les candidatures de ce projet, de façon idempotente (table `processed_events`).

## Règles métier
- Montant demandé > 0 et compris dans `[minAmount, maxAmount]` du programme, sinon 400.
- Le type du projet doit figurer dans `eligibleProjectTypes` du programme, sinon 400.
- Une seule candidature **en cours** (`DRAFT` ou `SUBMITTED`) par couple projet et programme, sinon 409.
- `ACCEPTED` exige `grantedAmount` > 0 et ≤ montant demandé. Une transition non autorisée donne 409.
- Les erreurs sont en `application/problem+json`.

## État
Conception (contrat d'API et plan). Le code Spring Boot sera ajouté dans ce dossier (`pom.xml`, `src/`, `Dockerfile`) à partir de `Backend/service-template`.
