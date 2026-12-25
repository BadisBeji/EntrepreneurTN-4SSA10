# Keycloak (authentification)

Keycloak gère les comptes, les rôles et émet les JWT. Hors cours (choix de l'équipe) : aucun code à écrire, seulement de la configuration. Le microservice commun **user-service** (`Backend/user-service`) s'appuie dessus : c'est lui qui expose l'inscription (`POST /api/auth/register`), la connexion (`POST /api/auth/login`) et les profils par l'API de la plateforme. Il tourne dans Docker (`docker-compose.yml` à la racine du dépôt), avec RabbitMQ.

| | |
|---|---|
| Port | **8180** (8888 : Gateway ; 8080 et 8081 sont souvent pris par Oracle et Apache) |
| Realm | `entrepreneurtn`, importé automatiquement depuis `realm-entrepreneurtn.json` |
| Client | `entrepreneurtn-client` (public, mot de passe direct autorisé pour Postman) |
| Rôles | `ENTREPRENEUR` (donné par défaut à chaque inscription), `ADMIN` |
| Comptes de test | `entrepreneur.test` / `Entre#2026` (ENTREPRENEUR) ; `admin.test` / `Admin#2026` (ADMIN + ENTREPRENEUR). **Mots de passe de test uniquement, pour le développement local.** |
| Console d'administration | http://localhost:8180 : `admin` / `admin` (développement local) |

## Démarrer (Docker Desktop doit être lancé)
```
docker compose up -d        # depuis la racine du dépôt : Keycloak + RabbitMQ
docker compose down         # arrêter (les comptes créés à la main sont perdus, le realm est réimporté au prochain démarrage)
```
Le premier démarrage télécharge les images, puis Keycloak met environ 1 minute à être prêt. Test : http://localhost:8180/realms/entrepreneurtn/.well-known/openid-configuration doit répondre.

Si tu modifies `realm-entrepreneurtn.json` : `docker compose down` puis `docker compose up -d` (le realm est importé à la création du conteneur).

## Obtenir un token (Postman)
`POST http://localhost:8180/realms/entrepreneurtn/protocol/openid-connect/token`, corps `x-www-form-urlencoded` :

| clé | valeur |
|---|---|
| grant_type | `password` |
| client_id | `entrepreneurtn-client` |
| username | `entrepreneur.test` |
| password | `Entre#2026` |

La réponse contient `access_token` (valable 1 h). Dans Postman : onglet *Authorization* → *Bearer Token*. Dans Swagger (`http://localhost:8888/swagger-ui.html`) : bouton **Authorize**, coller le token (sans le mot `Bearer`).

## Ce que les services lisent dans le JWT
- `sub` : identifiant unique de l'utilisateur (à utiliser comme propriétaire des projets).
- `preferred_username`, `email`.
- `realm_access.roles` : `ENTREPRENEUR`, `ADMIN` (convertis en `ROLE_ENTREPRENEUR`, `ROLE_ADMIN`).

## Inscription
Page de compte Keycloak : http://localhost:8180/realms/entrepreneurtn/account (lien « S'inscrire »). Plus tard, le frontend Angular utilisera le flux *Authorization Code*.
