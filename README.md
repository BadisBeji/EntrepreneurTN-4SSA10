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

Socle commun (Gateway, Eureka, Keycloak, modèle de service) : mis en place par Badis Beji sur `main`.

> **Évolution depuis la validation 1 :** l'`auth-service` devient le **user-service** (microservice commun), construit **au-dessus de Keycloak** : Keycloak gère les comptes, les rôles et l'émission des JWT, et le user-service expose l'inscription, la connexion et les profils par l'API de la plateforme. Le schéma ci-dessous et le dossier technique montrent encore l'`auth-service` : ils seront mis à jour.

## Architecture
![Architecture globale](Documentation/Diagrams/01_architecture_globale.png)

| Composant | Rôle | Port | Base |
|---|---|---|---|
| api-gateway | entrée unique, routes `lb://` via Eureka, vérification du JWT, Swagger unifié | 8888 | - |
| eureka-server | annuaire des services | 8761 | - |
| Keycloak | comptes, rôles, émission des JWT (realm `entrepreneurtn`) | 8180 | - |
| user-service (commun) | inscription, connexion, profils (au-dessus de Keycloak) | 8087 | aucune (comptes dans Keycloak) |
| RabbitMQ | broker des événements asynchrones | 5672 (console 15672) | - |
| roadmap-service | projets, feuille de route, progression | 8082 | MySQL `roadmap_db` |
| legal-service | démarches légales et administratives | 8083 | MySQL `legal_db` |
| finance-service | facturation, comptabilité et gestion du capital | 8084 | MySQL `finance_db` |
| marketing-service | veille concurrentielle et campagnes marketing | 8085 | MySQL `marketing_db` |
| supplier-service | fournisseurs et commandes d'achat | 8086 | MySQL `supplier_db` |

Communication : **REST synchrone** (OpenFeign) de roadmap vers legal et finance ; **événements asynchrones** (RabbitMQ) : `ProcedureCompleted`, `InvoiceIssued` et `CampaignLaunched` vers roadmap, `OrderConfirmed` de supplier vers finance.

## Technologies
Angular · Spring Boot 3.5 (Java 17) · Spring Cloud Gateway · Eureka · OpenFeign · Keycloak (OAuth2 / JWT) + Spring Security (resource server) · MySQL (phpMyAdmin) · RabbitMQ · Swagger / OpenAPI · Git.

## Structure du dépôt
```
Backend/        eureka-server, api-gateway, keycloak (realm), user-service (commun), service-template (modèle à copier),
                roadmap-service, legal-service, finance-service, marketing-service, supplier-service
                (un service par dossier : pom.xml, src/, openapi.yaml, README.md)
Frontend/       application Angular
Documentation/  dossier technique, présentation, diagrammes
```
Chaque service contient son contrat d'API : `Backend/<service>/openapi.yaml`.

## Organisation
- Branches : `main` (stable), `develop`, `feature/<service>-<sujet>` ; fusion par Pull Request relue par un autre membre.
- Gestion du projet : GitHub Projects (tableau des tâches par service).

## Lancer le projet
Tout tourne sur **une seule machine** (sans Docker). Prérequis : Java 17, Maven, XAMPP (MySQL, root sans mot de passe) et Docker Desktop (Keycloak et RabbitMQ, via `docker-compose.yml`).

Ordre de démarrage, un terminal par composant :

| # | Composant | Commande | Vérification |
|---|---|---|---|
| 1 | MySQL | XAMPP Control Panel → Start | phpMyAdmin |
| 2 | Keycloak + RabbitMQ | `docker compose up -d` (racine du dépôt) | http://localhost:8180 (~1 min) et http://localhost:15672 (guest / guest) |
| 3 | eureka-server | `mvn spring-boot:run` dans `Backend/eureka-server` | http://localhost:8761 |
| 4 | Services métier | `mvn spring-boot:run` dans chaque dossier (messagerie : `MESSAGING_ENABLED=true`) | apparaissent **UP** dans Eureka |
| 5 | api-gateway | `mvn spring-boot:run` dans `Backend/api-gateway` | http://localhost:8888/swagger-ui.html |

### Tester (Swagger et Postman, via la Gateway uniquement)
1. Token : `POST /api/auth/login` du **user-service** (via la Gateway, sans token) avec `{"email":"entrepreneur.test","password":"Entre#2026"}` : copie le `accessToken`. Pour un nouveau compte : `POST /api/auth/register`. Autre possibilité, directement chez Keycloak : voir `Backend/keycloak/README.md`.
2. **Swagger** : http://localhost:8888/swagger-ui.html, choisir le service dans la liste, bouton **Authorize**, coller le token.
3. **Postman** : toutes les requêtes vont sur `http://localhost:8888/api/...` avec *Bearer Token*. Ne jamais appeler un service directement (son port) : la Gateway est l'entrée unique.

### Chaque membre : une interaction synchrone et une asynchrone
- **Synchrone** : appel REST d'un service à un autre via Eureka + OpenFeign (`PeerClient` dans `Backend/service-template`). Le JWT est propagé.
- **Asynchrone** : événement RabbitMQ (`DomainEvent`, exchange `entrepreneurtn.events`, une file par service). Modèle d'émission et de réception dans `service-template`.

### Créer ton service
**Lire `AGENTS.md`** (règles de l'équipe, événements, tests, Git : à donner aussi à ton agent IA), puis `Backend/service-template/README.md` (copier, renommer, brancher ta base et tes interactions). Service de référence complet : `Backend/roadmap-service` (sur la branche `feature/roadmap-service` tant que la PR n'est pas fusionnée).
