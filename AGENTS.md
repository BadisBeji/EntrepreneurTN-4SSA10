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
| funding-service | 8088 | Abdelkader |
| user-service (commun) | 8087 | inscription, connexion et profils ; comptes dans Keycloak, profil dans PostgreSQL |
| Frontend Angular 22 | 4200 | **hors Docker** : `npm start` dans `Frontend/` (Node ≥ 24.15) ; toutes les API passent par la Gateway 8888 |
| MySQL XAMPP | 3306 | facultatif pour le développement hors conteneurs ; non modifié par Compose |

### Bases isolées par service

| Service | Moteur et base | Port hôte | Adresse dans Docker |
|---|---|---|---|
| roadmap | MySQL 8.4 `roadmap_db` | 3307 | `mysql:3306` |
| legal | MySQL 8.4 `legal_db` | 3307 | `mysql:3306` |
| marketing | MySQL 8.4 `marketing_db` | 3307 | `mysql:3306` |
| finance | PostgreSQL 17 `finance_db` | 5433 | `postgres:5432` |
| user | PostgreSQL 17 `user_db` | 5433 | `postgres:5432` |
| supplier | MongoDB 8 `supplier_db` | 27017 | `mongo:27017`, `authSource=admin` (profil `supplier`) |
| funding | MySQL 8.4 `funding_db` | 3307 | `mysql:3306` |

**Un serveur par moteur** (un conteneur MySQL, un conteneur PostgreSQL, MongoDB seulement avec le profil `supplier`), et **une base par service** dans ce serveur : une base n'est jamais partagée entre services. Les bases sont créées au premier démarrage par `docker/mysql-init` et `docker/postgres-init`. Identifiants de développement : `app` / `app` ; MySQL root `root` / `root`. Finance et supplier restent à adapter par leurs propriétaires aux moteurs choisis. Les [justifications](Documentation/Justification_bases_de_donnees.md) détaillent ces décisions.

**Ports et noms ne changent pas** : la Gateway route sur `spring.application.name`, les autres membres comptent sur ces ports.

## 2. Démarrer ton service (ordre)
1. Lancer Docker Desktop, vérifier `docker info`.
2. `docker compose up -d --wait --wait-timeout 300` : Keycloak, RabbitMQ, MySQL et PostgreSQL uniquement.
3. En mode IntelliJ : démarrer Eureka, ton service, puis la Gateway avec `mvn spring-boot:run`. Les propriétés MySQL existantes pointent encore vers XAMPP ; pour utiliser les bases Docker depuis Windows, définir `SPRING_DATASOURCE_URL` avec `localhost` et le port hôte du tableau, puis l'utilisateur et le mot de passe `app`.
4. En mode conteneurs : `docker compose --profile apps up -d --build --wait --wait-timeout 300` lance le socle applicatif (Eureka, Gateway, user, roadmap). Le front se lance à part : `npm start` dans `Frontend/`. Ajouter `--profile legal`, `finance`, `marketing`, `supplier` ou `funding` lorsque le Dockerfile du membre est prêt. Copier le Dockerfile et `.dockerignore` de `service-template`, puis adapter le port.
5. Interface : http://localhost:4200. Swagger : http://localhost:8888/swagger-ui.html. Dans l'interface, le compte de démonstration utilise `entrepreneur.test@entrepreneurtn.tn` / `Entre#2026`.

Les conteneurs attendent leurs dépendances saines. Les services utilisent les noms Docker, jamais `localhost`, pour joindre bases, Eureka, RabbitMQ et Keycloak. Conserver ensemble l'émetteur JWT externe et le `jwk-set-uri` interne du compose. Le navigateur continue d'appeler la Gateway sur `localhost:8888`.

`down` conserve les volumes des bases. Keycloak est éphémère après recréation du conteneur ; les comptes importés reviennent. Avant de revenir à IntelliJ, arrêter les applications du profil `apps` pour libérer leurs ports.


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
| roadmap | **appelle** legal (`GET /api/procedures?projectType=`) et finance (`GET /api/projects/{id}/summary`) | **consomme** `ProcedureCompleted`, `InvoiceIssued`, `CampaignLaunched` ; **publie** `ProjectDeleted` |
| legal | est appelé par roadmap | **publie** `ProcedureCompleted` |
| finance | est appelé par roadmap | **publie** `InvoiceIssued` ; **consomme** `OrderConfirmed` (crée une dépense `EXPENSE`) |
| marketing | **appelle** roadmap `GET /api/projects/{id}` (vérifie que le projet existe avant de créer une campagne) | **publie** `CampaignLaunched` |
| supplier | **appelle** roadmap `GET /api/projects/{id}` (même vérification) | **publie** `OrderConfirmed` |
| funding | **appelle** roadmap `GET /api/projects/{id}` (type du projet pour l'éligibilité, et vérification avant création) | **publie** `FundingGranted` ; **consomme** `ProjectDeleted` |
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
| `FundingGranted` | funding-service | `projectId`, `applicationId`, `programId`, `grantedAmount`, `grantedAt` (pas encore de consommateur ; pistes : roadmap ou finance) |
| `UserRegistered` | user-service | `userId`, `email`, `registeredAt` (jamais de mot de passe) |
| `ProjectDeleted` | roadmap-service | `projectId`, `ownerId` : chaque service peut supprimer ses données liées à ce projet (consommation recommandée, pas encore implémentée) |

- Publier **après** l'enregistrement en base du changement de statut qui le déclenche, jamais avant.
- Consommer de façon **idempotente** (un même événement reçu deux fois ne doit pas casser les données).
- Chaque service garde sa propre copie de `DomainEvent` (le convertisseur JSON se base sur le type du `@RabbitListener`, pas sur la classe de l'émetteur).
- RabbitMQ doit tourner pour la messagerie : `MESSAGING_ENABLED=true` (défaut `false` dans le modèle ; `true` dans roadmap-service).

## 6. Tester son service
Comme dans le cours, les tests se font **à la main** avec Swagger UI et Postman ; aucun test automatique (JUnit, Vitest, Playwright) n'est exigé ni ajouté au socle. Les tests déjà présents dans un service restent à la charge de son responsable.
- Parcours à faire avant ta PR : token (`POST /api/auth/login`) → Swagger (`Authorize`) → requête via la Gateway → événement visible dans la console RabbitMQ (http://localhost:15672).
- Vérifier au minimum : création (201), validation (400), absence de token (401), ressource inconnue (404), et une règle métier propre à ton service.

## 7. Git
- `main` = stable (le socle y est). `develop` n'est pas utilisé tant qu'il n'y a pas besoin.
- Branches `feature/<service>-<sujet>`, commits en français ou anglais clairs, une PR par fonctionnalité.
- Ne jamais committer : `target/`, `.env`, `application-local.properties`, `node_modules/`.
- Si deux membres touchent le même fichier du socle, merger `main` dans ta branche avant la PR.

## 8. Pièges connus
- Port pris sur le poste de Badis : 8080 (Oracle) et 8081 (Apache) : c'est pourquoi la Gateway est sur 8888.
- Keycloak met ~1 minute à démarrer ; un `401` juste après `docker compose up` peut venir de là.
- Eureka : un service met ~30 s à apparaître UP ; la Gateway renvoie 503 avant (`lb://` sans instance).
- Les documents **phase 2** et le schéma global sont à jour avec **user-service** au-dessus de Keycloak. Les Word/PPT initiaux et les autres diagrammes de validation 1 restent historiques : ne pas reprendre leurs anciennes mentions d'auth-service, de Gateway 8080 ou de six MySQL.
- **Inscription et connexion** : `POST /api/auth/register` et `POST /api/auth/login` (user-service) sont publics. Tout nouveau compte est `ENTREPRENEUR`. Pour tester, on peut se connecter avec ces routes plutôt qu'avec Postman : le `accessToken` renvoyé s'utilise tel quel dans **Authorize**.

## 9. Frontend commun

Angular 22 standalone, signals et syntaxe `@if/@for`, Tailwind 4 et composants Helm copiés dans `Frontend/src/app/ui/`. Les primitives viennent de Spartan Brain et les icônes du package officiel `@lucide/angular`. Public Sans est auto-hébergée. Le [README frontend](Frontend/README.md), PRODUCT.md et DESIGN.md sont les références.

- Node compatible : `^22.22.3`, `^24.15.0` ou `>=26`. Le build Docker utilise Node 24 ; installer avec `npm ci`.
- Dossiers : `core/auth`, `core/http`, `core/config`, `layout`, `shared`, `ui`, puis un dossier `features/<domaine>` par domaine.
- Routes : `/connexion`, `/inscription`, `/`, `/projets`, `/projets/nouveau`, `/projets/:projectId/feuille-de-route`, `/profil`. Les onglets juridique, finance, marketing et fournisseurs sont préparés dans leur domaine et restent désactivés tant qu'ils sont des squelettes.
- Tous les appels passent par `API_BASE_URL`. Aucun appel direct à un port de service ; aucun propriétaire envoyé par le formulaire.
- Access token en mémoire, refresh token dans `sessionStorage`, refresh partagé et un seul rejeu après 401. Utiliser la coquille existante, sans deuxième authentification.
- Chaque écran traite chargement, vide, erreur avec reprise et réussite. Préserver la saisie après erreur. Les changements optimistes doivent revenir à l'état précédent si l'API refuse.
- Navigation clavier, focus visible, champs nommés, messages accessibles, contrastes AA et mouvement réduit obligatoires. Textes en français et données réelles.
- Vérifications : `npm run lint` et `npm run build`, puis un parcours à la main dans le navigateur avec la pile Docker.

Les services API des quatre domaines des collègues contiennent des TODO explicites et des types issus de leurs contrats. Suivre le README du dossier. Ne pas relancer leur générateur de squelettes après implémentation sans préserver les changements du membre.
