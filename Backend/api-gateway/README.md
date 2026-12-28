# api-gateway

Spring Cloud Gateway (port **8888**, modifiable avec `GATEWAY_PORT`) : point d'entrée unique des clients (Angular, Postman, Swagger). Atelier 6 : parties 1 (projet), 3 (routes dynamiques `lb://` via Eureka) et 4 (Swagger unifié). La partie 2 (routes statiques) n'est pas reprise : les routes sont dynamiques.

- **Routage** (`src/main/resources/routes.properties`) : `/api/projects/**` et `/api/steps/**` → roadmap-service ; `/api/procedures/**` et `/api/trackings/**` → legal-service ; `/api/invoices/**`, `/api/transactions/**`, `/api/capital-contributions/**` → finance-service ; `/api/competitors/**` et `/api/campaigns/**` → marketing-service ; `/api/suppliers/**` et `/api/purchase-orders/**` → supplier-service ; `/api/funding-programs/**` et `/api/funding-applications/**` → funding-service. Les routes plus précises `/api/projects/{id}/transactions`, `/summary`, `/invoices`, `/capital`, `/competitors`, `/campaigns` et `/suppliers` sont déclarées avant `/api/projects/**` ; `/funding-eligibility` et `/funding-applications` (ajoutées à la fin du fichier) passent avant grâce à `order=-1`.
- **user-service (commun)** : `/api/auth/**` et `/api/users/**`. Seuls `/api/auth/register`, `/api/auth/login` et `/api/auth/refresh` sont accessibles **sans token** (on n'en a pas encore pour s'inscrire ou se connecter).
- **Sécurité** : le JWT Keycloak est vérifié (`SecurityConfig`) ; l'en-tête `Authorization` est transmis aux services, qui le vérifient aussi. Publics : Swagger, `/v3/api-docs`, `/actuator/health`.
- **Swagger unifié** : http://localhost:8888/swagger-ui.html (liste déroulante des 5 services ; chaque service expose `/v3/api-docs`, relayé par `/<service>/v3/api-docs`).
- **Load balancing** : logs `DEBUG` activés pour observer l'instance choisie (question 2.b de l'atelier). Lancer deux instances d'un service avec un autre `server.port` pour le voir.

État : fonctionne. Testé de bout en bout avec Keycloak, Eureka et un service réel : 401 sans token ou avec un faux token, routage `lb://` vers le service, JWT transmis, portail Swagger et `/<service>/v3/api-docs` accessibles.
