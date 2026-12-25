# Architecture de la phase 2

Le schéma [01_architecture_globale.png](01_architecture_globale.png) est celui du dossier technique ; [01_architecture_globale.mmd](01_architecture_globale.mmd) en donne une version Mermaid modifiable.

Le navigateur exécute Angular (lancé hors Docker sur 4200, `npm start`) et appelle la Gateway sur 8888. La Gateway route par Eureka et vérifie les JWT Keycloak. Chaque service vérifie aussi le JWT. User-service appelle Keycloak pour les comptes.

Un serveur par moteur et une base par service : un conteneur MySQL (roadmap_db, legal_db, marketing_db), un conteneur PostgreSQL (user_db, finance_db), un conteneur MongoDB (supplier_db, profil `supplier`). Aucune base n'est partagée entre services. Les volumes persistent après `down/up` ; Keycloak est éphémère.

`apps` lance Eureka, Gateway, user et roadmap avec l'infrastructure. Les quatre services en pointillés s'ajoutent avec leurs profils lorsque leurs propriétaires ont fourni leurs Dockerfiles.

Les appels synchrones métier utilisent OpenFeign : roadmap appelle legal et finance ; marketing et supplier vérifient les projets auprès de roadmap. Les événements RabbitMQ sont `ProcedureCompleted`, `InvoiceIssued`, `CampaignLaunched`, `OrderConfirmed`, `UserRegistered` et `ProjectDeleted`. Les détails des producteurs et consommateurs sont dans AGENTS.md.
