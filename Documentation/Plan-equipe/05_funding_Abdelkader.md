# Plan : funding-service (Abdelkader)

Bienvenue dans l'équipe ! Lire d'abord le [README de ce dossier](README.md) (surtout la section 8, guide pas à pas commun) et `AGENTS.md` à la racine.

## 0. En bref
Tu arrives après les autres, mais tout le socle est prêt : Eureka, Gateway, Keycloak, RabbitMQ, Docker Compose, le modèle de service et le frontend. **Ton contrat d'API est déjà écrit** ([`Backend/funding-service/openapi.yaml`](../../Backend/funding-service/openapi.yaml)). Ta route Gateway, ton bloc `docker-compose` (profil `funding`), ta base `funding_db` et le squelette de ton onglet front existent aussi. Il te reste à coder le service.

| # | Tâche | Durée indicative | Obligatoire |
|---|---|---|---|
| 1 | Créer le service depuis `service-template` | une demi-journée | oui |
| 2 | Entités, base `funding_db`, catalogue initial | 1 jour | oui |
| 3 | Appel synchrone à roadmap et éligibilité | une demi-journée | oui |
| 4 | Candidatures et transitions de statut | 1 jour | oui |
| 5 | Publier `FundingGranted` (asynchrone) | une demi-journée | oui |
| 6 | Consommer `ProjectDeleted` | 1 h | recommandé |
| 7 | Dockerfile | 1 h | oui |
| 8 | Onglet « Funding » du front | 2 jours | oui |

## 1. Ton service en une minute (à savoir dire à l'oral)
- **Rôle** : aider l'entrepreneur à **financer** son projet. Le service propose :
  - un **catalogue** de programmes tunisiens (prêts BTS, accompagnement BFPME, microcrédit, avantages Startup Act, fonds d'investissement) ;
  - la liste des programmes **compatibles** avec un projet ;
  - le **suivi des candidatures** jusqu'à la décision.
- **Base** : MySQL `funding_db` (conteneur `mysql`, port hôte 3307).
- **Synchrone** : tu appelles roadmap `GET /api/projects/{id}` par OpenFeign, avec le jeton de l'utilisateur (`FeignAuthConfig`). Cet appel sert à deux choses :
  1. lire le **type** du projet (`INDIVIDUEL`, `SOCIETE`, `STARTUP`) pour calculer l'éligibilité ;
  2. vérifier que le projet **appartient** à l'utilisateur avant de créer une candidature. roadmap répond 403 ou 404 : tu réponds **404**. roadmap est arrêté : tu réponds **503**.
- **Asynchrone** :
  - tu **publies** `FundingGranted {projectId, applicationId, programId, grantedAmount, grantedAt}` quand une candidature passe à `ACCEPTED` ;
  - tu **consommes** `ProjectDeleted` pour effacer les candidatures d'un projet supprimé.
- **Transitions** : `DRAFT → SUBMITTED → ACCEPTED | REJECTED` ; `DRAFT` ou `SUBMITTED → WITHDRAWN`. Toute autre transition donne 409.

### Pourquoi MySQL (à savoir défendre)
- Un programme a plusieurs candidatures, une candidature appartient à un programme : c'est une **relation** classique, avec une clé étrangère et des jointures simples.
- Les montants sont des `DECIMAL(12,3)` (décimal exact, trois chiffres pour les millimes) : MySQL les gère parfaitement.
- Les données ont un schéma stable, sans attributs variables : pas besoin de MongoDB.
- C'est le moteur du cours, et il est déjà dans le compose (un serveur MySQL, une base par service : `funding_db` n'appartient qu'à toi).

## 2. Tâche 1 : créer le service
1. Créer ta branche depuis `main` à jour :
   ```powershell
   git checkout main
   git pull origin main
   git checkout -b feature/funding-service-init
   ```
2. Copier le **contenu** de `Backend/service-template` dans `Backend/funding-service/`. **Garder** le `README.md` et le `openapi.yaml` déjà présents : ne pas les écraser.
3. Suivre `Backend/service-template/README.md` :
   - `pom.xml` : `artifactId` et `name` = `funding-service` ;
   - renommer le package en `com.entrepreneurtn.funding` et la classe principale en `FundingApplication` ;
   - `application.properties` : `spring.application.name=funding-service` (**exactement**, la Gateway route sur ce nom), `server.port=8088` ;
   - base : `spring.datasource.url=jdbc:mysql://localhost:3307/funding_db`, utilisateur `app`, mot de passe `app` ;
   - `app.messaging.enabled=${MESSAGING_ENABLED:true}` et `app.messaging.bindings=ProjectDeleted` ;
   - supprimer `TemplateController` une fois ton propre contrôleur écrit.
4. Ajouter `@EnableFeignClients` sur la classe principale (si absent).

**Si ta base n'existe pas encore.** `docker/mysql-init` ne s'exécute qu'à la **première** création du volume MySQL. Si le volume existait déjà sur ton PC, crée la base une fois à la main :
```powershell
docker compose exec mysql mysql -uroot -proot -e "CREATE DATABASE IF NOT EXISTS funding_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci; GRANT ALL PRIVILEGES ON funding_db.* TO 'app'@'%';"
```

## 3. Tâche 2 : entités et catalogue

Packages : `com.entrepreneurtn.funding.{config,web,service,domain,client,messaging}`. Copier les patrons de `Backend/roadmap-service` (entités, DTO en `record`, erreurs `ResponseStatusException`).

**Table `funding_programs`** (entité `FundingProgram`)

| Colonne | Type | Remarque |
|---|---|---|
| `id` | BIGINT, identity | |
| `name` | VARCHAR(150), non nul | |
| `organization` | VARCHAR(150), non nul | BTS, BFPME, Enda Tamweel… |
| `kind` | VARCHAR(20), enum | `GRANT`, `LOAN`, `MICROCREDIT`, `EQUITY`, `GUARANTEE` |
| `min_amount`, `max_amount` | DECIMAL(12,3), facultatifs | `BigDecimal` en Java |
| `eligible_project_types` | VARCHAR(60) | ex. `INDIVIDUEL,SOCIETE` (ou `@ElementCollection`) |
| `description` | VARCHAR(2000) | |
| `info_url` | VARCHAR(300) | lien officiel |
| `to_verify` | BOOLEAN | `true` : information à confirmer auprès de l'organisme |
| `active` | BOOLEAN | seuls les programmes actifs sont listés |

**Table `funding_applications`** (entité `FundingApplication`)

| Colonne | Type | Remarque |
|---|---|---|
| `id` | BIGINT, identity | |
| `project_id` | BIGINT, non nul | id du projet **chez roadmap** : pas de clé étrangère vers une autre base |
| `owner_id` | VARCHAR(36), non nul | `jwt.getSubject()`, jamais lu dans le corps |
| `program_id` | FK → `funding_programs` | `@ManyToOne` |
| `requested_amount` | DECIMAL(12,3), non nul | |
| `granted_amount` | DECIMAL(12,3), facultatif | rempli à l'acceptation |
| `status` | VARCHAR(20) | `DRAFT`, `SUBMITTED`, `ACCEPTED`, `REJECTED`, `WITHDRAWN` |
| `notes` | VARCHAR(1000) | |
| `created_at`, `submitted_at`, `decided_at` | `Instant` (UTC) | |

**Table `processed_events`** : copier celle de roadmap (`id` VARCHAR(64), `processed_at`). Elle sert à l'idempotence de `ProjectDeleted`.

**Catalogue initial.** Au démarrage, si la table est vide, insérer 5 à 8 programmes, avec un `CommandLineRunner` ou un `data.sql`. Exemples de programmes à décrire : prêt BTS pour petit projet, accompagnement BFPME, microcrédit d'une association de microfinance, avantages du label Startup Act, fonds d'investissement pour startups. **Prendre les informations sur les sites officiels**, mettre le lien dans `info_url` et `to_verify = true` : montants et conditions changent, et on ne doit pas présenter une information non vérifiée comme sûre. C'est la même prudence que la feuille de route de roadmap.

**Routes du catalogue** :
- `GET /api/funding-programs?projectType=&kind=` (filtres facultatifs) ;
- `GET /api/funding-programs/{id}` (404 si inconnu) ;
- `POST /api/funding-programs`, réservé aux ADMIN : `@PreAuthorize("hasRole('ADMIN')")` et `@EnableMethodSecurity` sur `SecurityConfig`. Vérifier `minAmount ≤ maxAmount`, sinon 400.

## 4. Tâche 3 : appel synchrone à roadmap et éligibilité
1. Créer `client/RoadmapClient` :
   ```java
   @FeignClient(name = "roadmap-service", configuration = FeignAuthConfig.class)
   public interface RoadmapClient {
       @GetMapping("/api/projects/{id}")
       ProjectDto project(@PathVariable("id") Long id);

       @JsonIgnoreProperties(ignoreUnknown = true)
       record ProjectDto(Long id, String name, String projectType, String sector) {}
   }
   ```
   `FeignAuthConfig` se copie depuis le template. Il transmet le jeton de l'utilisateur ; sans lui, roadmap répond 401.
2. Ajouter des délais courts dans `application.properties`, pour ne pas bloquer si roadmap ne répond pas :
   ```properties
   spring.cloud.openfeign.client.config.roadmap-service.connect-timeout=2000
   spring.cloud.openfeign.client.config.roadmap-service.read-timeout=3000
   ```
3. Une méthode `requireProject(projectId)` dans ton service, qui traduit les erreurs :
   - `FeignException.NotFound` ou `FeignException.Forbidden` → 404 « Projet X introuvable » (on ne révèle pas qu'il existe chez quelqu'un d'autre) ;
   - toute autre `FeignException` → 503 « roadmap-service indisponible : réessayez dans un instant ».
4. `GET /api/projects/{id}/funding-eligibility` :
   - lit le projet chez roadmap ;
   - renvoie les programmes actifs dont `eligibleProjectTypes` contient son type, avec une phrase `reason` (ex. « Ouvert aux startups ») et `alreadyApplied` (une candidature en cours existe déjà pour ce programme).

## 5. Tâche 4 : candidatures
- `POST /api/funding-applications` crée une candidature en `DRAFT`. Contrôles, dans cet ordre :
  1. `@Valid` (montant > 0, champs obligatoires) → 400 ;
  2. programme inconnu ou inactif → 404 ;
  3. `requireProject` → 404 ou 503 ;
  4. type du projet non éligible → 400 ;
  5. montant hors de `[minAmount, maxAmount]` → 400 ;
  6. candidature déjà en cours (`DRAFT` ou `SUBMITTED`) pour ce projet et ce programme → 409.
- `GET /api/projects/{id}/funding-applications?status=` : appelle `requireProject`, puis liste.
- `GET /api/funding-applications/{id}` : 404 si inconnue ou si `ownerId` ≠ utilisateur (sauf ADMIN).
- `PATCH /api/funding-applications/{id}/status` :
  - transitions autorisées : `DRAFT → SUBMITTED | WITHDRAWN`, `SUBMITTED → ACCEPTED | REJECTED | WITHDRAWN`, sinon **409** ;
  - `SUBMITTED` remplit `submittedAt` ; `ACCEPTED` et `REJECTED` remplissent `decidedAt` ;
  - `ACCEPTED` exige `grantedAmount` > 0 et ≤ montant demandé, sinon 400.
- Mettre les transitions dans une `Map<Status, Set<Status>>` : la règle est lisible d'un coup d'œil et facile à expliquer à l'oral.

## 6. Tâche 5 : publier `FundingGranted`
Quand une candidature passe à `ACCEPTED` :
1. dans la méthode `@Transactional`, publier un **événement Spring interne** (`ApplicationEventPublisher`), par exemple `FundingGrantedEvent(applicationId, projectId, programId, grantedAmount)` ;
2. un `@TransactionalEventListener(phase = AFTER_COMMIT)` envoie le message RabbitMQ `DomainEvent.of("FundingGranted", "funding-service", data)` avec `data = {projectId, applicationId, programId, grantedAmount, grantedAt}`.

**Pourquoi après le commit** : si l'enregistrement échoue, on n'annonce jamais une décision qui n'existe pas. C'est exactement ce que fait roadmap pour `ProjectDeleted` (`Backend/roadmap-service/.../messaging/EventPublisher.java` : à copier). RabbitMQ en panne ne doit pas faire échouer la requête : capturer `AmqpException` et journaliser.

Aucun service ne consomme encore `FundingGranted`. Pistes à présenter à l'oral :
- roadmap pourrait cocher une étape « obtenir un financement » ;
- finance pourrait enregistrer automatiquement un revenu ou un apport.

L'exchange accepte le message même sans consommateur, et le message est visible dans la console RabbitMQ quand une file est liée.

## 7. Tâche 6 (recommandée) : consommer `ProjectDeleted`
README, section 8.5 :
- `app.messaging.bindings=ProjectDeleted` ;
- un `@RabbitListener` sur `funding-service.queue` ;
- si l'id de l'événement est déjà dans `processed_events`, ignorer ;
- sinon, supprimer les candidatures du `projectId` (`@Modifying @Query("delete from FundingApplication a where a.projectId = :projectId")`) et enregistrer l'id, **dans la même transaction**.

## 8. Tâche 7 : Dockerfile
README, section 8.1 : copier `Dockerfile` et `.dockerignore` de `service-template`, avec `EXPOSE 8088`. Le bloc `funding-service` du compose est **déjà écrit** : `jdbc:mysql://mysql:3306/funding_db`, `app` / `app`, Eureka, RabbitMQ, Keycloak (section 8.2).
```powershell
docker compose --profile apps --profile funding up -d --build --wait
```
Vérifier que le service est `healthy`, UP dans Eureka, et présent dans le Swagger de la Gateway (menu `funding-service`).

## 9. Tâche 8 : onglet « Funding »
Dossier : `Frontend/src/app/features/funding/`. Le squelette contient déjà les routes, les types issus de ton contrat et le service d'API avec tes 8 méthodes. Brancher d'abord `pending` (README, section 8.3).

Écran conseillé, en trois parties :
1. **Programmes pour ce projet** (`getEligibility`) : cartes avec organisme, nature, montants (pipe `MoneyPipe`), lien officiel (nouvel onglet, `rel="noopener noreferrer"`), mention « à confirmer auprès de l'organisme » si `toVerify`, et bouton « Candidater » (désactivé si `alreadyApplied`).
2. **Formulaire de candidature** : montant demandé, avec vérification des bornes du programme **dès le formulaire** (le serveur vérifie aussi), et notes.
3. **Mes candidatures** (`listApplications`) :
   - filtre par statut ;
   - badge de statut ;
   - boutons qui ne proposent **que** les transitions permises : « Soumettre », « Retirer », puis « Acceptée » (avec le montant obtenu) ou « Refusée » ;
   - confirmation avant de retirer.
4. **Erreurs** : 400 sous le champ concerné, 404 (projet introuvable), 409 (notification, puis recharger la liste), 503 (« La feuille de route est indisponible, réessayez dans un instant » et bouton « Réessayer »), liste vide, chargement.

Enfin, activer l'onglet dans `project-shell.html` (README, section 8.4, chemin `funding`), puis lancer `npm run lint` et `npm run build`.

## 10. Tester à la main (README, section 8.6)
Via Swagger (http://localhost:8888/swagger-ui.html, menu `funding-service`), après `POST /api/auth/login` et **Authorize** :
1. `GET /api/funding-programs` : le catalogue initial.
2. Créer un projet `STARTUP` chez roadmap, puis appeler `GET /api/projects/{id}/funding-eligibility` : seuls les programmes ouverts aux startups apparaissent.
3. Créer une candidature : 201 en `DRAFT`. Recommencer pour le même programme : 409. Montant hors bornes : 400. `projectId` inconnu : 404. Sans jeton : 401.
4. `DRAFT → ACCEPTED` : 409. `DRAFT → SUBMITTED → ACCEPTED` avec `grantedAmount` : 200, et `FundingGranted` est visible dans les logs et la console RabbitMQ (http://localhost:15672).
5. `docker compose stop roadmap-service`, puis créer une candidature : 503. Redémarrer roadmap.
6. Supprimer le projet depuis le front : ses candidatures disparaissent de `funding_db`.
7. `POST /api/funding-programs` avec `entrepreneur.test` : 403 ; avec `admin.test` : 201.

## 11. Questions probables à l'oral
- **Pourquoi appeler roadmap au lieu de copier les projets dans ta base ?** Une seule source de vérité : le projet appartient à roadmap. Copier créerait des données qui divergent. L'appel est court, avec des délais limités et un 503 propre si roadmap est arrêté.
- **Pourquoi 404 et pas 403 quand le projet est à quelqu'un d'autre ?** Pour ne pas révéler qu'un projet existe sous cet identifiant.
- **Pourquoi `ownerId` dans ta table si roadmap vérifie déjà ?** Pour lire ou modifier une candidature existante sans rappeler roadmap à chaque fois, et sans jamais faire confiance à un identifiant envoyé par le client.
- **Pourquoi publier après le commit ?** Pour ne jamais annoncer une décision qui serait annulée par un rollback.
- **Que se passe-t-il si `ProjectDeleted` arrive deux fois ?** Rien : l'id est mémorisé dans `processed_events`, et supprimer des lignes déjà supprimées ne casse rien.
- **Pourquoi `BigDecimal` et `DECIMAL(12,3)` ?** Un `double` fait des erreurs d'arrondi (0,1 + 0,2 ≠ 0,3). L'argent exige un décimal exact, avec trois décimales pour les millimes du dinar.
