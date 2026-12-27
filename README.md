# EntrepreneurTN

Plateforme web qui accompagne les **entrepreneurs et petites agences tunisiennes** dans le lancement et la gestion de leur activité : feuille de route, démarches légales et administratives, facturation et comptabilité, marketing et veille concurrentielle, fournisseurs.

> Projet de l'unité **Architecture web distribuée** (ESPRIT, 4SSA10) . Le code est en cours de développement.

## Équipe
| Membre | Microservice |
|---|---|
| Badis Beji | roadmap-service |
| Yakine Sehli| legal-service |
| Mohammed Saadallah | finance-service |
| Ilyes Anene | marketing-service |
| Khaled Khalil | supplier-service |
| Abdelkader | funding-service |

Socle commun (Gateway, Eureka, Keycloak, modèle de service) : mis en place par Badis Beji sur `main`.

Le **user-service** commun s'appuie sur Keycloak pour les comptes, les rôles et l'émission des JWT. Il expose l'inscription, la connexion, le renouvellement de session et les profils PostgreSQL. Le schéma et les documents **phase 2** décrivent cette architecture ; les documents initiaux sont conservés comme historique.

## Architecture
![Architecture globale](Documentation/Diagrams/01_architecture_globale.png)

| Composant | Rôle | Port | Base |
|---|---|---|---|
| api-gateway | entrée unique, routes `lb://` via Eureka, vérification du JWT, Swagger unifié | 8888 | - |
| eureka-server | annuaire des services | 8761 | - |
| Keycloak | comptes, rôles, émission des JWT (realm `entrepreneurtn`) | 8180 | - |
| user-service (commun) | inscription, connexion, profils (au-dessus de Keycloak) | 8087 | PostgreSQL `user_db` (comptes dans Keycloak) |
| RabbitMQ | broker des événements asynchrones | 5672 (console 15672) | - |
| roadmap-service | projets, feuille de route, progression | 8082 | MySQL `roadmap_db` |
| legal-service | démarches légales et administratives | 8083 | MySQL `legal_db` |
| finance-service | facturation, comptabilité et gestion du capital | 8084 | PostgreSQL `finance_db` (migration par Mohammed) |
| marketing-service | veille concurrentielle et campagnes marketing | 8085 | MySQL `marketing_db` |
| supplier-service | fournisseurs et commandes d'achat | 8086 | MongoDB `supplier_db` (implémentation par Khaled) |
| funding-service | aides et financements (programmes, éligibilité, candidatures) | 8088 | MySQL `funding_db` (implémentation par Abdelkader) |
| frontend | Angular 22 : authentification, projets, feuille de route et profil ; lancé hors Docker (`npm start`) | 4200 | - |

Communication : **REST synchrone** (OpenFeign) de roadmap vers legal et finance ; **événements asynchrones** (RabbitMQ) : `ProcedureCompleted`, `InvoiceIssued` et `CampaignLaunched` vers roadmap, `OrderConfirmed` de supplier vers finance ; funding appelle roadmap (`GET /api/projects/{id}`) et publie `FundingGranted`.

## Technologies
Angular 22 · TypeScript 6 · Tailwind 4 · Spartan UI · Spring Boot 3.5 (Java 17) · Spring Cloud Gateway · Eureka · OpenFeign · Keycloak (OAuth2 / JWT) + Spring Security (resource server) · MySQL 8.4 · PostgreSQL 17 · MongoDB 8 · RabbitMQ · Docker Compose · Swagger / OpenAPI · Git.

## Structure du dépôt
```
Backend/        eureka-server, api-gateway, keycloak (realm), user-service (commun), service-template (modèle à copier),
                roadmap-service, legal-service, finance-service, marketing-service, supplier-service, funding-service
                (un service par dossier : pom.xml, src/, openapi.yaml, README.md)
Frontend/       application Angular
Documentation/  dossier technique, présentation, diagrammes
```
Chaque service contient son contrat d'API : `Backend/<service>/openapi.yaml`.

## Organisation
- Branches : `main` (stable), `develop`, `feature/<service>-<sujet>` ; fusion par Pull Request relue par un autre membre.
- Gestion du projet : GitHub Projects (tableau des tâches par service).

## Lancer le projet
Tout tourne sur **une seule machine**, avec Docker Desktop démarré (`docker info`). Exécuter les commandes Compose à la racine du dépôt. Les images Java sont construites depuis les sources avec Maven et Java 17 ; Java et Maven sur Windows ne sont nécessaires que pour travailler hors conteneurs.

### Mode 1 — infrastructure Docker, services dans IntelliJ

```powershell
docker compose up -d --wait --wait-timeout 300
```

Lance uniquement Keycloak, RabbitMQ et les six bases. Démarrer ensuite Eureka, les services métier et la Gateway avec IntelliJ ou `mvn spring-boot:run` dans leurs dossiers. Les ressources externes d'un service exécuté sur Windows utilisent `localhost` et les ports hôte ci-dessous.

Si le mode `apps` tourne déjà, arrêter ses applications avant de revenir à IntelliJ : `docker compose --profile apps stop frontend api-gateway user-service roadmap-service eureka-server`. Une commande `up` sans profil ne les arrête pas automatiquement.

Pour roadmap, legal et marketing, les propriétés existantes pointent toujours vers XAMPP (3306). On peut garder XAMPP, ou choisir leur MySQL Docker en définissant, dans le terminal ou la configuration IntelliJ de **chaque service**, `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME=app` et `SPRING_DATASOURCE_PASSWORD=app`. Exemple pour roadmap :

```powershell
$env:SPRING_DATASOURCE_URL='jdbc:mysql://localhost:3307/roadmap_db'
$env:SPRING_DATASOURCE_USERNAME='app'
$env:SPRING_DATASOURCE_PASSWORD='app'
mvn -f Backend/roadmap-service/pom.xml spring-boot:run
```

User-service utilise PostgreSQL sur `localhost:5433` avec `app` / `app` par défaut. Voir les [règles communes et choix de bases](Documentation/Plan-equipe/README.md).

### Mode 2 — socle entièrement dans Docker

```powershell
docker compose --profile apps up -d --build --wait --wait-timeout 300
```

Ajoute Eureka, Gateway, user-service et roadmap-service. Le frontend se lance à part : `npm start` dans `Frontend/` (Node ≥ 24.15). Chaque démarrage attend les dépendances saines. Les quatre services Java s'exécutent avec un utilisateur non root. Le premier build télécharge les images et dépendances Maven ; les builds suivants réutilisent le cache.

Accès : http://localhost:4200 (application), http://localhost:8761 (Eureka), http://localhost:8888/swagger-ui.html (API). Dans l'application, utiliser `entrepreneur.test@entrepreneurtn.tn` / `Entre#2026`, ou créer un compte. Le parcours inscription → connexion → projet → feuille de route → profil fonctionne sans Swagger. Sans legal-service, la création reste possible avec les trois étapes finance/marketing ; le bilan indique une indisponibilité tant que finance-service n'est pas démarré. Les quatre onglets métier des collègues sont préparés et désactivés dans la navigation jusqu'à leur implémentation.

### Mode 3 — ajouter les services des collègues

Après ajout de leur Dockerfile et adaptation de leur base, combiner `apps` avec le ou les profils nécessaires :

```powershell
docker compose --profile apps --profile legal up -d --build --wait --wait-timeout 300
# Ajouter au besoin : --profile finance --profile marketing --profile supplier --profile funding
```

Les profils des collègues sont préparés dans le compose ; leurs Dockerfiles et leurs migrations restent leur responsabilité. Ils peuvent copier `Backend/service-template/Dockerfile` et `.dockerignore`, puis adapter le port. Activer un profil dont le Dockerfile n'existe pas échoue au build.

### Ports et données

| Composant | Hôte Windows | Adresse entre conteneurs |
|---|---|---|
| Frontend (hors Docker, `npm start`) | 4200 | - |
| Gateway | 8888 | `api-gateway:8888` |
| Eureka | 8761 | `eureka-server:8761` |
| Keycloak | 8180 | `keycloak:8080` |
| RabbitMQ | 5672, console 15672 | `rabbitmq:5672` |
| MySQL : `roadmap_db`, `legal_db`, `marketing_db`, `funding_db` | 3307 | `mysql:3306` |
| PostgreSQL : `user_db`, `finance_db` | 5433 | `postgres:5432` |
| MongoDB : `supplier_db` (profil `supplier`) | 27017 | `mongo:27017`, `authSource=admin` |

Ports des services : roadmap 8082, legal 8083, finance 8084, marketing 8085, supplier 8086, user 8087, funding 8088. Toutes les requêtes du client passent par la Gateway ; le frontend appelle `http://localhost:8888`.

Identifiants **de développement** : bases `app` / `app`, MySQL root `root` / `root`, Keycloak administration `admin` / `admin`, RabbitMQ `guest` / `guest`.

Un volume par moteur (`mysql-data`, `postgres-data`, `mongo-data`) ; chaque service garde sa propre base dedans. `docker compose --profile apps down` conserve ces données ; `up` les retrouve. Keycloak n'a pas de stockage persistant : après **recréation** du conteneur (down/up), seuls les comptes du realm importé restent. Un simple stop/start conserve le compte tant que le conteneur existe. RabbitMQ est également éphémère.

La suppression des volumes (`down -v`) efface les données : elle n'est pas nécessaire pour relancer.

### Dépannage

- `docker compose ps` donne les états ; `docker compose logs --tail 100 <service>` montre la cause d'une panne.
- Port occupé : arrêter l'instance IntelliJ ou l'ancien conteneur qui utilise ce port avant de lancer `apps`. XAMPP sur 3306 n'entre pas en conflit.
- 503 via la Gateway juste après démarrage : attendre l'enregistrement Eureka et son rafraîchissement, jusqu'à environ une minute.
- JWT refusé dans Docker : l'émetteur reste `http://localhost:8180/realms/entrepreneurtn` ; les conteneurs lisent les clés à `http://keycloak:8080/realms/entrepreneurtn/protocol/openid-connect/certs`. Conserver **les deux** variables `ISSUER_URI` et `JWK_SET_URI` du compose. Ne pas remplacer l'émetteur par l'adresse interne. Voir [Spring Security](https://docs.spring.io/spring-security/reference/6.5/reactive/oauth2/resource-server/jwt.html) et [Keycloak hostname](https://www.keycloak.org/server/hostname).
- Après un down/up, se reconnecter : les anciennes sessions et les comptes ajoutés à la main dans Keycloak ont disparu, même si leurs données applicatives persistent.

### Développer et vérifier le frontend

Avec Node compatible (`^22.22.3`, `^24.15.0` ou `>=26`) :

```powershell
cd Frontend
npm ci
npm start
# Dans un autre terminal, depuis Frontend :
npm run lint
npm run build
```

Le serveur de développement utilise aussi le port 4200 : arrêter le conteneur frontend avant `npm start`. Les parcours se vérifient à la main dans le navigateur, avec le profil `apps` lancé. Détails de l'authentification, routes et intégration des collègues : [README frontend](Frontend/README.md).

### Documents de référence

- [Plan et répartition de l'équipe](Documentation/Plan-equipe/README.md).
- [Dossier technique](Documentation/Dossier_technique_EntrepreneurTN.docx).
- [Choix des trois moteurs de bases](Documentation/Justification_bases_de_donnees.md).
- [Documentation actuelle, dossier technique et présentation](Documentation/README.md).
- [Règles de développement](AGENTS.md), [contexte produit](PRODUCT.md), [système visuel](DESIGN.md).

### Tester (Swagger et Postman, via la Gateway uniquement)
1. Token : `POST /api/auth/login` du **user-service** (via la Gateway, sans token) avec `{"email":"entrepreneur.test","password":"Entre#2026"}` : copie le `accessToken`. Pour un nouveau compte : `POST /api/auth/register`. Autre possibilité, directement chez Keycloak : voir `Backend/keycloak/README.md`.
2. **Swagger** : http://localhost:8888/swagger-ui.html, choisir le service dans la liste, bouton **Authorize**, coller le token.
3. **Postman** : toutes les requêtes vont sur `http://localhost:8888/api/...` avec *Bearer Token*. Ne jamais appeler un service directement (son port) : la Gateway est l'entrée unique.

### Chaque membre : une interaction synchrone et une asynchrone
- **Synchrone** : appel REST d'un service à un autre via Eureka + OpenFeign (`PeerClient` dans `Backend/service-template`). Le JWT est propagé.
- **Asynchrone** : événement RabbitMQ (`DomainEvent`, exchange `entrepreneurtn.events`, une file par service). Modèle d'émission et de réception dans `service-template`.

### Créer ton service
**Lire `AGENTS.md`** (règles de l'équipe, événements, tests, Git : à donner aussi à ton agent IA), puis `Backend/service-template/README.md` (copier, renommer, brancher ta base et tes interactions). Service de référence complet : `Backend/roadmap-service`.
