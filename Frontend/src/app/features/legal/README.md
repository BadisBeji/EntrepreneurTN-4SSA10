# Juridique

Ce dossier est le point d'entrée frontend de **legal-service**. Lire le [plan de la personne](../../../../../Documentation/Plan-equipe/01_legal_Yakine.md).

La route est intégrée au projet et l'onglet « Juridique » est actif dans `../projects/project-shell.html` (chemin `juridique`).

## API et types

Les types sont issus du contrat OpenAPI courant ; les champs facultatifs et valeurs nulles sont conservés.
L'API passe par `API_BASE_URL` (Gateway 8888) et l'intercepteur de la coquille gère le jeton et son renouvellement.

| Méthode                | Endpoint                           |
| ---------------------- | ---------------------------------- |
| `listProcedures`       | `GET /api/procedures`              |
| `createProcedure`      | `POST /api/procedures`             |
| `getProcedure`         | `GET /api/procedures/{id}`         |
| `listTrackings`        | `GET /api/trackings?projectId=`    |
| `createTracking`       | `POST /api/trackings`              |
| `updateTrackingStatus` | `PATCH /api/trackings/{id}/status` |

## Écran

`legal.page.ts` / `legal.page.html` : une seule page dans l'onglet du projet.

- En-tête : nombre de démarches terminées sur celles suivies, et taille du catalogue du type de projet.
- Catalogue du type du projet (`ProjectsApi.get(id)` donne `projectType`), croisé avec les suivis du projet :
  titre, organisme, délai estimé, description et documents requis (mention « Obligatoire » / « Facultatif »).
- Bouton « Commencer le suivi » si aucun suivi, sinon sélecteur de statut `NOT_STARTED` → `IN_PROGRESS` → `COMPLETED`.
- Le passage à `COMPLETED` demande confirmation (« Cette démarche est terminée ? La feuille de route sera mise à jour. ») ;
  la feuille de route n'est pas modifiée depuis le front, c'est l'événement `ProcedureCompleted` qui s'en charge.
- États traités : chargement, liste vide, erreur avec reprise (`Réessayer`), 409 (déjà suivie → rechargement),
  404 (projet/suivi introuvable → rechargement ou erreur de page), 403 (suivi d'un autre), 503 (message + `Réessayer`).
- Bonus ADMIN : formulaire d'ajout d'une démarche au catalogue (`createProcedure`), affiché seulement si `AuthService.isAdmin()`.

Après toute modification : `npm run lint` et `npm run build`, puis vérifier l'écran à la main.

Régénération des types et squelettes : `python tools/generate-domain-contracts.py` depuis Frontend, avec PyYAML installé.
Attention : cette commande remplace les squelettes ; ne plus l'utiliser après leur implémentation sans préserver vos changements.
