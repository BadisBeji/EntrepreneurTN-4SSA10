# Keycloak (authentification)

Keycloak remplace l'ancien `auth-service` : il gère les comptes, les rôles et émet les JWT. Hors cours (choix de l'équipe) : aucun code à écrire, seulement de la configuration.

| | |
|---|---|
| Port | **8180** (8080 est réservé à la Gateway) |
| Realm | `entrepreneurtn` (importé depuis `realm-entrepreneurtn.json`) |
| Client | `entrepreneurtn-client` (public, mot de passe direct autorisé pour Postman) |
| Rôles | `ENTREPRENEUR` (donné par défaut à chaque inscription), `ADMIN` |
| Comptes de test | `entrepreneur.test` / `Entre#2026` (ENTREPRENEUR) ; `admin.test` / `Admin#2026` (ADMIN + ENTREPRENEUR). **Mots de passe de test uniquement, pour le développement local.** |

## Installation (sans Docker, une fois par machine)
1. Télécharger le zip « Keycloak » (distribution *Quarkus*, 26.x) sur https://www.keycloak.org/downloads et le décompresser, par exemple dans `C:\keycloak`.
2. Java 17 est déjà requis par le projet : rien d'autre à installer.
3. Lancer `Backend/keycloak/start-keycloak.bat` en donnant le dossier de Keycloak (voir le script). Le realm est importé au démarrage.
4. Console d'administration : http://localhost:8180 (au premier lancement, créer l'admin avec les variables du script).

## Obtenir un token (Postman)
`POST http://localhost:8180/realms/entrepreneurtn/protocol/openid-connect/token`, corps `x-www-form-urlencoded` :

| clé | valeur |
|---|---|
| grant_type | `password` |
| client_id | `entrepreneurtn-client` |
| username | `entrepreneur.test` |
| password | `Entre#2026` |

La réponse contient `access_token` (valable 1 h). Dans Postman : onglet *Authorization* → *Bearer Token*. Dans Swagger (`http://localhost:8080/swagger-ui.html`) : bouton **Authorize**, coller le token (sans le mot `Bearer`).

## Ce que les services lisent dans le JWT
- `sub` : identifiant unique de l'utilisateur (à utiliser comme propriétaire des projets).
- `preferred_username`, `email`.
- `realm_access.roles` : `ENTREPRENEUR`, `ADMIN` (convertis en `ROLE_ENTREPRENEUR`, `ROLE_ADMIN`).

## Inscription
Page d'inscription Keycloak : http://localhost:8180/realms/entrepreneurtn/account (lien « S'inscrire »), ou via l'écran de connexion Angular (flux *Authorization Code*, à brancher plus tard dans le frontend).
