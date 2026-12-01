# user-service

Microservice **commun** de l'équipe : inscription, connexion et profils des utilisateurs. Il est construit **au-dessus de Keycloak** : les comptes, les mots de passe et les rôles vivent dans Keycloak, ce service n'a donc **pas de base de données**.

| | |
|---|---|
| Port | 8087 |
| Nom Eureka | `user-service` |
| Données | aucune base : tout est dans Keycloak (realm `entrepreneurtn`) |
| Responsable | toute l'équipe (service commun) |
| Contrat d'API | [`openapi.yaml`](openapi.yaml) (à ouvrir dans https://editor.swagger.io) |

## Pourquoi ce service, puisque Keycloak existe déjà
Keycloak émet et vérifie les jetons ; ce service est la **porte d'entrée applicative** :
- l'inscription et la connexion passent par l'API de la plateforme (`/api/auth/...`) et par la Gateway, sans que le client connaisse Keycloak ;
- il impose les règles du projet : tout nouveau compte est `ENTREPRENEUR`, jamais `ADMIN` ;
- il expose le profil et l'administration des comptes, avec le contrat d'API de l'équipe.

## Requêtes
| Requête | Accès | Rôle |
|---|---|---|
| `POST /api/auth/register` | public | Crée un compte (`email`, `password` de 8 à 72 caractères, `fullName` avec prénom et nom). Rôle `ENTREPRENEUR` uniquement : un champ `role` envoyé est ignoré. 201, 400, 409 (e-mail déjà pris), 503 |
| `POST /api/auth/login` | public | `email` (ou nom d'utilisateur Keycloak) + `password` : renvoie `accessToken`, `refreshToken`, `expiresIn` (3600 s). 401 si les identifiants sont faux |
| `POST /api/auth/refresh` | public | Nouveau `accessToken` à partir du `refreshToken`. 401 si invalide ou expiré |
| `GET /api/users/me` | connecté | Profil lu dans le JWT (aucun appel à Keycloak) |
| `GET /api/users?first=&max=` | ADMIN | Liste des comptes, 50 au plus par page |
| `GET /api/users/{id}` | ADMIN | Un compte par son identifiant Keycloak (UUID). 404 s'il n'existe pas |

L'`id` d'un utilisateur est l'UUID Keycloak : c'est le `sub` du JWT, donc le `ownerId` utilisé par tous les autres services.

## Interactions
- **Appelle Keycloak** (HTTP, synchrone) : le client public `entrepreneurtn-client` pour `login` et `refresh` (comme Postman) ; l'API d'administration, avec le compte admin du realm `master`, pour créer et lire les comptes. Keycloak indisponible : **503**, sans détail interne. Si l'attribution du rôle échoue après la création, le compte est supprimé (pas de compte sans rôle).
- **Publie** (asynchrone, RabbitMQ) : `UserRegistered {userId, email, registeredAt}` après une inscription réussie. Aucun service ne le consomme encore (l'exchange l'ignore tant qu'aucune file n'est liée). Un RabbitMQ en panne ne fait pas échouer l'inscription. Le mot de passe n'apparaît jamais dans l'événement ni dans les journaux.
- **Est appelé par** : la Gateway et le frontend (inscription, connexion).

## Sécurité
- Seuls `register`, `login` et `refresh` sont publics, à la fois dans ce service et dans la Gateway. Tout le reste exige un JWT Keycloak.
- Le service se connecte à l'administration de Keycloak avec `admin` / `admin` (le compte du `docker-compose.yml`). **Mots de passe de développement uniquement** : en dehors du poste local, les définir avec `KEYCLOAK_ADMIN_USER` et `KEYCLOAK_ADMIN_PASSWORD`. Une évolution plus propre serait un client Keycloak dédié avec seulement les droits de gestion des utilisateurs.

## Lancer
Voir le `README.md` à la racine. Résumé : `docker compose up -d` (Keycloak et RabbitMQ), Eureka, puis `UserServiceApplication` (`mvn spring-boot:run`), puis la Gateway. **Pas besoin de MySQL.** Sans RabbitMQ : `MESSAGING_ENABLED=false`.

Variables utiles : `KEYCLOAK_URL` (défaut `http://localhost:8180`), `KEYCLOAK_ADMIN_USER`, `KEYCLOAK_ADMIN_PASSWORD`, `MESSAGING_ENABLED`.

## Essai manuel (Swagger : http://localhost:8888/swagger-ui.html, service `user-service`)
1. `POST /api/auth/register` avec `{"email":"sarra@exemple.tn","password":"Secret#2026","fullName":"Sarra Ben Ali"}` : 201, rôle `ENTREPRENEUR`. Le renvoyer : 409.
2. `POST /api/auth/login` avec le même e-mail et mot de passe : copie le `accessToken`.
3. **Authorize** (cadenas) : colle le `accessToken` (sans le mot `Bearer`).
4. `GET /api/users/me` : ton profil. `GET /api/users` : 403 (réservé aux ADMIN).
5. Reconnecte-toi avec `admin.test` / `Admin#2026` (le nom d'utilisateur est accepté) et refais `GET /api/users` : la liste des comptes.
6. Le même `accessToken` fonctionne sur les autres services (ex. `GET /api/projects` dans roadmap).

## Tests
`mvn test` (25 tests) passe sans Keycloak, Eureka ni RabbitMQ : l'API est testée avec un Keycloak simulé, et la vraie conversation HTTP avec Keycloak (URL, formulaire, en-têtes, JSON) contre un serveur simulé.

## État
Implémenté et testé : tests automatiques, et vérification réelle via la Gateway contre le Keycloak du `docker-compose` (inscription sans token, e-mail déjà pris, connexion, refresh, `/me`, token accepté par roadmap, refus 403 d'un utilisateur normal, liste et détail pour l'ADMIN, aucun mot de passe dans les journaux). Le compte de test créé a été supprimé de Keycloak.
