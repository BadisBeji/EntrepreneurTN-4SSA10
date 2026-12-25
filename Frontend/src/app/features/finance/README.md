# Finance

Ce dossier est le point d'entrée frontend de **finance-service**. Lire le [plan de la personne](../../../../../Documentation/Plan-equipe/02_finance_Mohammed.md).

La route est intégrée au projet. Son onglet est désactivé visuellement tant que cette page reste un squelette. Quand les écrans sont prêts, remplacer la page et activer le lien dans `../projects/project-shell.html`.

## API et types

Les types sont issus du contrat OpenAPI courant ; les champs facultatifs et valeurs nulles sont conservés. Les méthodes du service API sont des TODO explicites et ne font aucun appel réseau. Implémenter la méthode privée `pending` avec HttpClient (ou remplacer les corps) en gardant les types, l'URL de base injectée et les paramètres de projet.

| Méthode                     | Endpoint                              |
| --------------------------- | ------------------------------------- |
| `createInvoice`             | `POST /api/invoices`                  |
| `getInvoice`                | `GET /api/invoices/{id}`              |
| `listInvoices`              | `GET /api/projects/{id}/invoices`     |
| `updateInvoiceStatus`       | `PATCH /api/invoices/{id}/status`     |
| `createTransaction`         | `POST /api/transactions`              |
| `listTransactions`          | `GET /api/projects/{id}/transactions` |
| `getSummary`                | `GET /api/projects/{id}/summary`      |
| `createCapitalContribution` | `POST /api/capital-contributions`     |
| `listCapitalContributions`  | `GET /api/projects/{id}/capital`      |

Le navigateur appelle exclusivement `apiBaseUrl` (Gateway 8888). Garder les identifiants de projet dans les emplacements prévus par le contrat. Ne pas inventer une route de liste absente du contrat ; discuter toute extension avec le responsable du service.

## Écrans et états

Les écrans attendus et règles métier sont dans le plan lié plus haut. Chaque écran traite chargement, liste vide, erreur avec reprise, validation et réussite. La coquille gère le token et son renouvellement ; ne pas créer une deuxième authentification.

## Exemple complet à reprendre

La [liste des projets](../projects/projects.page.ts) et son [template](../projects/projects.page.html) montrent chargement, recherche, état vide et erreur. Le [formulaire de création](../projects/create-project.page.ts) et son [template](../projects/create-project.page.html) montrent Reactive Forms, validation, état d'envoi, gestion d'erreur et notification. Utiliser les composants partagés et `@ui/button`, `@ui/input`, `@ui/label`.

Après toute modification : `npm run lint`, `npm test`, `npm run build`. Ajouter des tests d'API et de formulaire. Les sources backend des autres membres restent hors de ce dossier.

Régénération des types et squelettes : `python tools/generate-domain-contracts.py` depuis Frontend, avec PyYAML installé. Attention : cette commande remplace les squelettes ; ne plus l'utiliser après leur implémentation sans préserver vos changements.
