# user-service

Microservice **commun** de l'équipe : inscription, connexion et profils des utilisateurs. Il est construit **au-dessus de Keycloak** : les comptes, les mots de passe et les rôles vivent dans Keycloak. Les informations applicatives du profil sont conservées dans une base **PostgreSQL dédiée**.

| | |
|---|---|
| Port | 8087 |
| Nom Eureka | `user-service` |
| Données | comptes dans Keycloak (realm `entrepreneurtn`) ; profils dans PostgreSQL (`user_db`) |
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
| `GET /api/users/me/profile` | connecté | Profil applicatif ; 200 avec `userId` et les autres champs à `null` s'il n'existe pas encore (aucune écriture) |
| `PUT /api/users/me/profile` | connecté | Crée ou remplace `phone`, `company`, `region`, `bio` ; 200, 400 si invalide |
| `GET /api/users?first=&max=` | ADMIN | Liste des comptes, 50 au plus par page |
| `GET /api/users/{id}` | ADMIN | Un compte par son identifiant Keycloak (UUID). 404 s'il n'existe pas |

L'`id` d'un utilisateur est l'UUID Keycloak : c'est le `sub` du JWT, donc le `ownerId` utilisé par tous les autres services.

## Base de données et choix de PostgreSQL
`user_db` appartient uniquement à ce service. La migration Flyway `V1__user_profiles.sql` crée `user_profiles` : `user_id VARCHAR(36)` (clé primaire, `sub` Keycloak), `phone VARCHAR(30)`, `company VARCHAR(150)`, `region VARCHAR(100)`, `bio VARCHAR(500)` et `updated_at TIMESTAMP NOT NULL` (UTC). Hibernate valide le schéma au démarrage et ne le modifie pas.

PostgreSQL convient à ces données structurées : la clé primaire garantit un profil par utilisateur et les transactions rendent la création ou mise à jour atomique. L'upsert exécute `INSERT ... ON CONFLICT DO NOTHING`, puis une mise à jour dans la même transaction : deux premières écritures concurrentes ne provoquent pas de doublon ni de conflit de clé. Cette syntaxe fonctionne aussi sur H2 en mode PostgreSQL pour les tests. La base ne contient ni compte, ni mot de passe, ni copie des rôles.

L'identifiant est toujours lu dans le JWT : aucun identifiant fourni dans le corps ou l'URL ne permet de cibler un autre profil, même pour un ADMIN. `GET /api/users/me` garde son comportement initial (JWT uniquement). Le téléphone est facultatif : vide ou 6 à 20 caractères (chiffres, espaces, `+`), avec au moins un chiffre. Les longueurs maximales sont 150 pour l'entreprise, 100 pour la région et 500 pour la bio. `PUT` remplace tous les champs : une valeur omise devient `null` ; `null` et `""` permettent d'effacer un champ.

## Interactions
- **Appelle Keycloak** (HTTP, synchrone) : le client public `entrepreneurtn-client` pour `login` et `refresh` (comme Postman) ; l'API d'administration, avec le compte admin du realm `master`, pour créer et lire les comptes. Keycloak indisponible : **503**, sans détail interne. Si l'attribution du rôle échoue après la création, le compte est supprimé (pas de compte sans rôle).
- **Publie** (asynchrone, RabbitMQ) : `UserRegistered {userId, email, registeredAt}` après une inscription réussie. Aucun service ne le consomme encore (l'exchange l'ignore tant qu'aucune file n'est liée). Un RabbitMQ en panne ne fait pas échouer l'inscription. Le mot de passe n'apparaît jamais dans l'événement ni dans les journaux.
- **Est appelé par** : la Gateway et le frontend (inscription, connexion).

## Sécurité
- Seuls `register`, `login` et `refresh` sont publics, à la fois dans ce service et dans la Gateway. Tout le reste exige un JWT Keycloak.
- Le service se connecte à l'administration de Keycloak avec `admin` / `admin` (le compte du `docker-compose.yml`). **Mots de passe de développement uniquement** : en dehors du poste local, les définir avec `KEYCLOAK_ADMIN_USER` et `KEYCLOAK_ADMIN_PASSWORD`. Une évolution plus propre serait un client Keycloak dédié avec seulement les droits de gestion des utilisateurs.

## Lancer
Voir le `README.md` à la racine. Résumé : `docker compose up -d --wait --wait-timeout 300` lance l'infrastructure, dont Keycloak, RabbitMQ et PostgreSQL ; démarrer ensuite Eureka, `UserServiceApplication` (`mvn spring-boot:run`) et la Gateway. Sans RabbitMQ : `MESSAGING_ENABLED=false`.

Pour lancer également les services et le frontend dans Docker :

```powershell
docker compose --profile apps up -d --build --wait --wait-timeout 300
```

Les commandes Compose s'exécutent à la racine du dépôt. La base `user_db` vit dans le conteneur `postgres` partagé avec `finance_db` (une base par service, un serveur par moteur). Identifiants de développement uniquement. Depuis Windows : `jdbc:postgresql://localhost:5433/user_db`, utilisateur `app`, mot de passe `app`. Dans Docker, le compose définit `jdbc:postgresql://postgres:5432/user_db`. Surcharge possible via `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`.

Variables utiles : `KEYCLOAK_URL` (défaut `http://localhost:8180`), `KEYCLOAK_ADMIN_USER`, `KEYCLOAK_ADMIN_PASSWORD`, `MESSAGING_ENABLED`.

## Essai manuel (Swagger : http://localhost:8888/swagger-ui.html, service `user-service`)
1. `POST /api/auth/register` avec `{"email":"sarra@exemple.tn","password":"Secret#2026","fullName":"Sarra Ben Ali"}` : 201, rôle `ENTREPRENEUR`. Le renvoyer : 409.
2. `POST /api/auth/login` avec le même e-mail et mot de passe : copie le `accessToken`.
3. **Authorize** (cadenas) : colle le `accessToken` (sans le mot `Bearer`).
4. `GET /api/users/me` : ton profil. `GET /api/users` : 403 (réservé aux ADMIN).
5. Reconnecte-toi avec `admin.test` / `Admin#2026` (le nom d'utilisateur est accepté) et refais `GET /api/users` : la liste des comptes.
6. Le même `accessToken` fonctionne sur les autres services (ex. `GET /api/projects` dans roadmap).
7. Avec le jeton de l'entrepreneur : `GET /api/users/me/profile` renvoie 200 avec des champs `null` ; `PUT /api/users/me/profile` avec `{"phone":"+216 20 123 456","company":"Atelier TN","region":"Tunis","bio":"Mon activité."}` renvoie le profil et `updatedAt` ; un nouveau GET renvoie les valeurs enregistrées.
8. Vérifier la ligne depuis la racine : `docker compose exec postgres psql -U app -d user_db -c "SELECT * FROM user_profiles;"`. Un second PUT remplace le profil, sans ajouter de ligne.

## Tests
`mvn test` passe sans PostgreSQL, Keycloak, Eureka ni RabbitMQ : H2 en mémoire en mode PostgreSQL exécute la vraie migration Flyway et Hibernate valide le schéma. L'API est testée avec un Keycloak simulé, et la vraie conversation HTTP avec Keycloak (URL, formulaire, en-têtes, JSON) contre un serveur simulé.

`UserProfileApiTest` vérifie le profil absent, la création persistée, les mises à jour répétées, l'effacement, les bornes de validation, les 401 et l'isolation entre deux utilisateurs (identifiants falsifiés dans le corps, les paramètres et les chemins). Les tests existants des comptes et de `/me` restent applicables.

## État
Le service initial a été vérifié via la Gateway contre le Keycloak du `docker-compose` (inscription, connexion, refresh, `/me`, droits ADMIN). Pour l'ajout du profil PostgreSQL, voir les [résultats de validation de l'étape 1](../../Documentation/Plan-equipe/RESULTAT_ETAPE_1.md).
