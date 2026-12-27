# Fournisseurs

Ce dossier est le point d'entrée frontend de **supplier-service**. Lire le [plan de la personne](../../../../../Documentation/Plan-equipe/04_supplier_Khaled.md).

L’onglet est actif : `suppliers.page` affiche les fournisseurs et les commandes d’achat, `supplier-form` et `order-form` sont les formulaires de création.

## API et types

Les types suivent `Backend/supplier-service/openapi.yaml` (identifiants MongoDB en texte) et sont maintenus à la main. Toutes les méthodes passent par `request`, qui appelle la Gateway.

| Méthode             | Endpoint                                 |
| ------------------- | ---------------------------------------- |
| `createSupplier`    | `POST /api/suppliers`                    |
| `getSupplier`       | `GET /api/suppliers/{id}`                |
| `listSuppliers`     | `GET /api/projects/{id}/suppliers`       |
| `createOrder`       | `POST /api/purchase-orders`              |
| `listOrders`        | `GET /api/purchase-orders?projectId=`    |
| `getOrder`          | `GET /api/purchase-orders/{id}`          |
| `updateOrderStatus` | `PATCH /api/purchase-orders/{id}/status` |

Le navigateur appelle exclusivement `apiBaseUrl` (Gateway 8888). Garder les identifiants de projet dans les emplacements prévus par le contrat. Ne pas inventer une route de liste absente du contrat ; discuter toute extension avec le responsable du service.

## Écrans et états

Les écrans attendus et règles métier sont dans le plan lié plus haut. Chaque écran traite chargement, liste vide, erreur avec reprise, validation et réussite. La coquille gère le token et son renouvellement ; ne pas créer une deuxième authentification.

## Exemple complet à reprendre

La [liste des projets](../projects/projects.page.ts) et son [template](../projects/projects.page.html) montrent chargement, recherche, état vide et erreur. Le [formulaire de création](../projects/create-project.page.ts) et son [template](../projects/create-project.page.html) montrent Reactive Forms, validation, état d'envoi, gestion d'erreur et notification. Utiliser les composants partagés et `@ui/button`, `@ui/input`, `@ui/label`.

Après toute modification : `npm run lint` et `npm run build`, puis vérifier l'écran à la main. Les sources backend des autres membres restent hors de ce dossier.

Ne pas relancer `tools/generate-domain-contracts.py` sur ce domaine : il remplacerait l’API et les types par des squelettes.
