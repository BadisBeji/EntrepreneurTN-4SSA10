# Plan : marketing-service (Ilyes)

Lire d'abord `README.md` de ce dossier et `AGENTS.md`. Ton service est déjà fonctionnel (6 tests). Cette phase ajoute Docker et tes écrans.

## 1. Dockerfile
- Copie `Backend/service-template/Dockerfile` et `.dockerignore` dans `Backend/marketing-service/` (port `8085`).
- Le bloc `marketing-service` (profil `marketing`) et sa base `marketing_db` (dans le conteneur `mysql`) sont **déjà préparés** dans `docker-compose.yml` : ils démarrent dès que ton `Dockerfile` existe.
- Pense à `MESSAGING_ENABLED=true` : chez toi la messagerie est **désactivée par défaut**. Le bloc du compose le fournit.
- **Critère** : `docker compose --profile apps --profile marketing up -d --build` : ton service est UP dans Eureka, et passer une campagne à `ACTIVE` fait avancer la feuille de route.

## 2. Base de données : MySQL (inchangée)
Sois prêt à argumenter : concurrents, observations et campagnes sont des données relationnelles simples (un concurrent a plusieurs observations, un projet a plusieurs campagnes). Pas de besoin de schéma souple ni de contraintes monétaires strictes.

## 3. Une amélioration à discuter
Ton changement de statut appelle roadmap en synchrone avant d'agir. Résultat : si roadmap est arrêté, on ne peut plus changer le statut d'une campagne (503), donc l'événement `CampaignLaunched` ne peut jamais attendre dans RabbitMQ. Option : enregistrer le propriétaire (`ownerId` = `sub` du JWT) à la création de la campagne, vérifier l'accès **localement** pour le changement de statut, et ne garder l'appel à roadmap que pour la création. Les tests sont à adapter. À décider ensemble, ce n'est pas obligatoire.

## 4. Écrans (onglet « Marketing » d'un projet)
Dossier : `Frontend/src/app/features/marketing/` (squelette fourni).
1. **Concurrents** : liste, ajout (nom, site, notes), et pour chacun un fil d'**observations** (veille) avec date, titre, source (lien externe, `rel="noopener"`), résumé.
2. **Campagnes** : liste filtrable par statut, création (canal `SOCIAL`, `EMAIL`, `EVENT`, `OTHER`, objectif, budget, dates ; fin avant début refusée dès le formulaire), changement de statut `DRAFT` puis `ACTIVE` puis `DONE`, en ne proposant que la transition valide.
3. **Lancer une campagne** : confirmation, puis indication que la feuille de route va se mettre à jour (événement asynchrone, léger délai possible).
4. Gérer : 404 (projet introuvable), 409, 503 (« roadmap indisponible » : message clair, bouton réessayer), liste vide, chargement.

## 5. Tests et fin
- Tests à la main via Swagger et Postman (pas de tests automatiques exigés).
- Démonstration : ajouter un concurrent et une observation, lancer une campagne, voir la feuille de route avancer.
- Pour l'oral : sync (appel à roadmap, OpenFeign), async (`CampaignLaunched`, avec la table des événements en attente pour ne rien perdre), pourquoi MySQL.
