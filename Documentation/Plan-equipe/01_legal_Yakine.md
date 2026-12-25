# Plan : legal-service (Yakine)

Lire d'abord `README.md` de ce dossier et `AGENTS.md`. Ton service est déjà fonctionnel (22 tests) : cette phase ajoute Docker et tes écrans.

## 1. Dockerfile
- Copie `Backend/service-template/Dockerfile` dans `Backend/legal-service/Dockerfile` (et `.dockerignore`) : seuls le nom du jar et le port (`8083`) peuvent changer.
- Le bloc `legal-service` (profil `legal`) et sa base `legal_db` (dans le conteneur `mysql`) sont **déjà préparés** dans `docker-compose.yml` : ils démarrent dès que ton `Dockerfile` existe.
- Variables à fournir au conteneur (déjà dans le bloc du compose) : URL de la base `legal_db` sur `mysql`, adresse d'Eureka, hôte RabbitMQ, `MESSAGING_ENABLED=true`, adresses Keycloak.
- **Critère** : `docker compose --profile apps --profile legal up -d --build` démarre ton service, il apparaît UP dans Eureka, et le Swagger de la Gateway sert `legal-service`.

## 2. Base de données : MySQL (inchangée)
Rien à migrer. Sois prêt à dire pourquoi : le catalogue de démarches, leurs documents requis et les suivis sont des données relationnelles classiques.

## 3. Écrans (onglet « Juridique » d'un projet)
Dossier : `Frontend/src/app/features/legal/` (le squelette est fourni : routes, service d'API vide, page vide).
1. **Catalogue** : liste des démarches du type du projet (`GET /api/procedures?projectType=`), avec autorité, délai estimé, documents requis (obligatoires ou non).
2. **Suivi** : pour chaque démarche, un bouton « Commencer le suivi » (`POST /api/trackings`), puis un changement de statut (`PATCH /api/trackings/{id}/status`).
3. **Terminer une démarche** : passer à `COMPLETED` doit afficher une confirmation, puis la feuille de route du projet (onglet de Badis) se met à jour toute seule : c'est l'événement `ProcedureCompleted`. Ne pas le « simuler » côté front.
4. Gérer : 409 (démarche déjà suivie), 404, 403 (pas ton suivi), service indisponible.
5. Bonus ADMIN : formulaire d'ajout d'une démarche (`POST /api/procedures`), visible seulement avec le rôle ADMIN.

## 4. Un point à régler dans ton service
`POST /api/trackings` ne vérifie pas que le projet appartient à l'utilisateur. Quelqu'un peut suivre une démarche pour le projet d'un autre, puis la terminer, ce qui ferait avancer les étapes de ce projet dans roadmap. Solution : appeler `roadmap-service` (`GET /api/projects/{id}`, OpenFeign, JWT propagé) avant de créer le suivi, comme le fait marketing, et répondre 404 si le projet n'est pas accessible. Ajoute le test correspondant.

## 5. Tests et fin
- `mvn test` vert sans infrastructure ; un test par écran critique du front (au minimum le service d'API).
- Démonstration : créer un projet, suivre une démarche, la terminer, voir la progression monter dans la feuille de route.
- Pour l'oral : sync (roadmap appelle ton catalogue), async (tu publies `ProcedureCompleted`), base MySQL et pourquoi.
