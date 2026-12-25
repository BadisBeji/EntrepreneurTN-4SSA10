# finance-service

Facturation, comptabilité simple et gestion du capital.

| | |
|---|---|
| Port | 8084 |
| Nom Eureka | `finance-service` |
| Base de données | MySQL (phpMyAdmin) – `finance_db` (créée au démarrage ; montants DECIMAL(12,3)) |
| Responsable | Mohammed Saadallah |
| Contrat d'API | [`openapi.yaml`](openapi.yaml) (à ouvrir dans https://editor.swagger.io) |

## Objets
| Objet | Table | Rôle |
|---|---|---|
| **Invoice** + **InvoiceLine** | `invoices`, `invoice_lines` | Facture d'un projet (client, dates, lignes, total calculé, statut) |
| **FinancialTransaction** | `transactions` | Revenu (`INCOME`) ou dépense (`EXPENSE`) d'un projet |
| **CapitalContribution** | `capital_contributions` | Apport au capital : `CASH` (numéraire) ou `IN_KIND` (nature) |
| **ProcessedEvent** | `processed_events` | Événements déjà reçus (idempotence) |

## Requêtes
| Requête | Rôle | Codes |
|---|---|---|
| `POST /api/invoices` | Créer une facture (statut `DRAFT`, numéro `INV-AAAA-NNNNN`, total calculé) | 201, 400, 401 |
| `GET /api/invoices/{id}` | Consulter une facture | 200, 401, 403, 404 |
| `GET /api/projects/{id}/invoices?status=` | Factures d'un projet, filtrables par statut | 200, 400, 401 |
| `PATCH /api/invoices/{id}/status` | Changer le statut (`SENT` publie `InvoiceIssued`) | 200, 400, 401, 403, 404, 409 |
| `POST /api/transactions` | Enregistrer un revenu ou une dépense | 201, 400, 401 |
| `GET /api/projects/{id}/transactions?from=&to=` | Transactions sur une période (bornes incluses, `AAAA-MM-JJ`) | 200, 400, 401 |
| `GET /api/projects/{id}/summary` | Bilan : revenus, dépenses, solde | 200, 401 |
| `POST /api/capital-contributions` | Enregistrer un apport au capital | 201, 400, 401 |
| `GET /api/projects/{id}/capital` | Capital total et liste des apports | 200, 401 |

## Règles métier
- **Total d'une ligne** = quantité × prix unitaire × (1 + TVA / 100), arrondi à 3 décimales. `vatRate` est un **pourcentage** (19 = 19 %). Le total de la facture est la somme des lignes.
- **Transitions de statut** (sinon **409**) : `DRAFT` → `SENT` ou `CANCELLED` ; `SENT` → `PAID`, `OVERDUE` ou `CANCELLED` ; `OVERDUE` → `PAID` ou `CANCELLED` ; `PAID` et `CANCELLED` sont définitifs.
- Montants strictement positifs (transactions, apports) ; `dueDate` ne peut pas précéder `issueDate` ; `to` ne peut pas précéder `from` (sinon **400**).
- **Bilan** = somme des `INCOME` moins somme des `EXPENSE` du projet. Les factures et le capital n'y entrent pas.
- **Accès** : chaque facture, transaction et apport appartient à l'utilisateur du JWT (`ownerId` = `sub` Keycloak). Un utilisateur ne voit que les siens (une facture d'un autre : **403**), un `ADMIN` voit tout. Le bilan suit la même règle : quand roadmap-service l'appelle avec le token de l'utilisateur, il reçoit son propre bilan.
- Erreurs en `application/problem+json`.

## Interactions
- **Est appelé par** (synchrone) : `roadmap-service` `GET /api/projects/{id}/summary`, pour le tableau de bord. finance-service n'appelle aucun autre service en synchrone.
- **Publie** (asynchrone, RabbitMQ) : `InvoiceIssued {projectId, invoiceId, issuedAt}` quand une facture passe à `SENT`.
  - Publié **après** la validation de la transaction en base (jamais avant). Si RabbitMQ est en panne, l'erreur est journalisée : la facture reste `SENT` et la requête réussit.
  - Une seule publication par facture (un second `SENT` est refusé en 409).
- **Consomme** (asynchrone) : `OrderConfirmed {projectId, orderId, totalAmount, confirmedAt}` (supplier-service) : crée une dépense `EXPENSE`, catégorie `ACHATS`, à la date de `confirmedAt`. File `finance-service.queue`. Traitement **idempotent** ; un message mal formé (projet ou montant invalide) est ignoré et journalisé.

### Point à valider avec Khaled (supplier-service)
L'événement `OrderConfirmed` ne contient pas l'utilisateur propriétaire du projet, alors que finance cloisonne les données par utilisateur. Le service s'en sort ainsi : il utilise `data.ownerId` **s'il est fourni** ; sinon, le propriétaire déjà connu du projet dans `finance_db` (par un apport, une transaction) ; sinon la dépense n'est visible que d'un `ADMIN`. **Le plus simple : que supplier-service ajoute `ownerId` (le `sub` du JWT de l'utilisateur qui confirme la commande) dans `data` de `OrderConfirmed`.** C'est un champ en plus, sans casser personne.

## Lancer
Voir le `README.md` à la racine (ordre de démarrage) et `AGENTS.md`. Résumé : MySQL, `docker compose up -d`, Eureka, puis ce service (`mvn spring-boot:run`, ou `FinanceApplication` dans IntelliJ), puis la Gateway. Sans RabbitMQ : `MESSAGING_ENABLED=false`.

Tester dans Swagger (http://localhost:8888/swagger-ui.html, choisir `finance-service`, **Authorize** avec le token Keycloak) :
1. `POST /api/invoices` avec `{"projectId":1,"clientName":"Client SARL","issueDate":"2026-12-01","dueDate":"2026-12-31","lines":[{"description":"Conception site","quantity":2,"unitPrice":100,"vatRate":19},{"description":"Hébergement","quantity":1,"unitPrice":50,"vatRate":0}]}` : total `288.000`.
2. `PATCH /api/invoices/{id}/status` avec `{"status":"SENT"}` : l'événement `InvoiceIssued` part (visible dans la console RabbitMQ http://localhost:15672, et la feuille de route du projet dans roadmap-service avance).
3. `POST /api/transactions`, puis `GET /api/projects/{id}/summary` : le bilan.
4. Pour `OrderConfirmed` : console RabbitMQ, exchange `entrepreneurtn.events`, routing key `OrderConfirmed`, propriété `content_type=application/json`, payload `{"id":"ord-1","type":"OrderConfirmed","source":"supplier-service","occurredAt":"2026-12-03T10:00:00Z","data":{"projectId":1,"orderId":9,"totalAmount":120.5,"confirmedAt":"2026-12-03T10:00:00Z"}}` (changer l'`id` à chaque envoi).

`mvn test` (17 tests) passe sans MySQL, Eureka, Keycloak ni RabbitMQ.

## État
Implémenté et testé : 17 tests automatiques (H2, JWT simulé, publication simulée) et vérification réelle via la Gateway avec Keycloak, Eureka, RabbitMQ et le vrai `roadmap-service` (facture, transitions, bilan, capital, appel synchrone du tableau de bord de roadmap, `InvoiceIssued` consommé par roadmap, `OrderConfirmed` consommé par finance). **Pas encore testé avec MySQL** (la vérification a utilisé H2) ni avec le vrai `supplier-service` (pas encore écrit).
