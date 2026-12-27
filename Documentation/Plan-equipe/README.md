# Plan d'équipe, phase 2 : Docker, bases de données, frontend

Document de référence pour toute l'équipe (et pour les agents IA). Lire aussi `AGENTS.md` à la racine.

**Avancement au 21 décembre 2026 :** le socle commun (profil user-service, Docker, frontend et squelettes des onglets) est livré sur la branche `frontend`. Les listes ci-dessous restent le plan de répartition ; chaque collègue intègre son service et son onglet.

## 1. Ce que le prof demande (schéma du tableau)
- **Docker partout** : un `Dockerfile` par service et un `docker-compose.yml` qui lance toute la pile (Eureka, bases, Keycloak, RabbitMQ, services, Gateway, front).
- **Un frontend** : écran de connexion, formulaire d'inscription, qui appellent l'API Gateway par une URL de base.
- **Un service User** (commun), avec sa propre base. Keycloak est relié à la Gateway (contrôle des JWT).
- **Au moins deux types de bases de données en plus de MySQL**, avec une justification de chaque choix. Lecture prudente retenue : **MySQL + PostgreSQL + MongoDB**.
- **Communication asynchrone** (RabbitMQ) entre services.
- Ordre de construction du tableau : 1 Eureka, 2 bases de données, 3 services, 4 API Gateway, 5 Front.

## 2. Répartition
| Qui | Service | Base | À faire dans cette phase |
|---|---|---|---|
| Badis | roadmap-service | MySQL | Docker (socle), front (socle, connexion, accueil, projets, feuille de route, profil) |
| Badis | user-service (commun) | **PostgreSQL** (profil) | profil en base, Docker |
| Yakine | legal-service | MySQL | Dockerfile, écrans « Juridique » |
| Mohammed | finance-service | **PostgreSQL** | migration vers PostgreSQL, Dockerfile, écrans « Finance » |
| Ilyes | marketing-service | MySQL | Dockerfile, écrans « Marketing » |
| Khaled | supplier-service | **MongoDB** | code du service sur MongoDB, Dockerfile, écrans « Fournisseurs » |
| Abdelkader (nouveau) | funding-service | MySQL | tout le service (aides et financements), Dockerfile, onglet « Funding » |

Chacun lit son plan : `01_legal_Yakine.md`, `02_finance_Mohammed.md`, `03_marketing_Ilyes.md`, `04_supplier_Khaled.md`, `05_funding_Abdelkader.md`.

**Règle** : on ne modifie pas le dossier `Backend/<service>` d'un autre membre. Les changements transverses (Gateway, compose, front commun) passent par Badis.

## 3. Choix des bases de données et arguments (à savoir défendre à l'oral)
Un **serveur par moteur** (un conteneur MySQL, un PostgreSQL, un MongoDB) et **une base par service** dans ce serveur : une base n'est jamais partagée entre services.

**PostgreSQL pour finance-service.**
- L'argent exige l'intégrité : transactions ACID, un montant ne doit jamais être perdu ni compté deux fois.
- `NUMERIC(12,3)` : arithmétique décimale exacte (pas d'erreur d'arrondi sur les millimes).
- Contraintes déclarées dans la base elle-même (`CHECK (amount > 0)`, statuts limités, clés étrangères entre factures et lignes) : la base protège les données même si le code a un bug.
- Les bilans sont des agrégations (somme des revenus, des dépenses, par période) : le SQL et l'optimiseur de PostgreSQL y excellent.

**PostgreSQL pour user-service (profil).**
- Données strictement structurées et relationnelles : un profil par utilisateur, clé primaire = identifiant Keycloak.
- Écriture « créer ou mettre à jour » atomique (`INSERT ... ON CONFLICT`).
- Les comptes et mots de passe restent dans Keycloak ; la base ne contient que le profil applicatif.

**MongoDB pour supplier-service.**
- Une commande fournisseur est un **agrégat** : un seul document contient ses lignes. On la lit et on la modifie d'un bloc, sans jointure.
- Les fournisseurs ont des attributs variables (certifications, conditions de livraison, contacts) : un schéma souple évite les colonnes presque vides.
- Pas de transaction multi-tables nécessaire : une commande = un document, et la mise à jour d'un document est atomique.

**MySQL pour roadmap, legal et marketing.** Données relationnelles classiques (projets et étapes, démarches et suivis, concurrents et campagnes), déjà écrites et testées sur MySQL ; la réécriture n'apporterait rien.

## 4. Architecture Docker
Un conteneur par composant. Ports de l'hôte :

| Conteneur | Image | Port hôte |
|---|---|---|
| eureka-server | build local | 8761 |
| api-gateway | build local | 8888 |
| keycloak | quay.io/keycloak/keycloak:26.4 | 8180 |
| rabbitmq | rabbitmq:4-management | 5672, 15672 |
| user-service / roadmap-service / legal-service / finance-service / marketing-service / supplier-service / funding-service | build local | 8087 / 8082 / 8083 / 8084 / 8085 / 8086 / 8088 |
| mysql (bases `roadmap_db`, `legal_db`, `marketing_db`, `funding_db`) | mysql:8.4 | 3307 |
| postgres (bases `user_db`, `finance_db`) | postgres:17 | 5433 |
| mongo (base `supplier_db`, profil `supplier`) | mongo:8 | 27017 |

Le **frontend n'est pas conteneurisé** (comme sur le tableau du prof, il n'a pas de Dockerfile) : `npm start` dans `Frontend/`, sur http://localhost:4200.

Les MySQL de XAMPP (3306) ne sont pas touchés. Identifiants de développement des bases : utilisateur `app`, mot de passe `app` (MySQL root : `root`). **Jamais en production.**

Profils du `docker-compose.yml` :
- `docker compose up -d` : **infrastructure seule** (Keycloak, RabbitMQ, bases). On lance ensuite les services dans IntelliJ, comme avant.
- `docker compose --profile apps up -d --build` : Eureka, Gateway, user, roadmap et front dans des conteneurs.
- `--profile legal`, `--profile finance`, `--profile marketing`, `--profile supplier`, `--profile funding` : ajoutés **par chaque membre quand son Dockerfile existe**.

## 5. Frontend
Angular + Tailwind + Spartan UI (équivalent de shadcn pour Angular). Les écrans de chaque domaine sont **dans la page d'un projet**, sous forme d'onglets : `/projets/:projectId/juridique`, `/finance`, `/marketing`, `/fournisseurs`, `/funding`. Tous vos services travaillent par `projectId`, donc c'est le découpage naturel. Badis fournit la coquille, le design et la connexion ; chacun remplit son onglet dans `Frontend/src/app/features/<domaine>/`.

## 6. Règles communes
- Branches `feature/<service>-<sujet>`, une Pull Request par fonctionnalité, relue par un autre membre.
- Tests à la main via Swagger et Postman, comme dans le cours. Jamais de mot de passe de production dans le dépôt.
- Mettre à jour l'`openapi.yaml` de votre service quand une route change.
- Chaque écran gère : chargement, liste vide, erreur (message utile), et le cas « token expiré » (géré par la coquille).

## 7. Ordre de travail
1. Badis : fusion de `user-service`, puis Docker de l'infrastructure et de ses services, puis la coquille du front. **Les autres peuvent commencer par leur Dockerfile et leur base dès maintenant.**
2. Chacun : base de données et Dockerfile de son service, puis ses écrans quand la coquille du front est fusionnée.
3. Tous : une démonstration complète depuis le navigateur, dans Docker.
