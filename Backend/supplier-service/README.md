# supplier-service

Fournisseurs et commandes d'achat (B2B).

| | |
|---|---|
| Port | 8086 |
| Base de données | MySQL (phpMyAdmin) – supplier_db (montants DECIMAL(12,3)) |
| Responsable | Khaled Khalil |
| Contrat d'API | [`openapi.yaml`](openapi.yaml) (à ouvrir dans https://editor.swagger.io) |

## Interactions
- **Publie** (asynchrone) : `OrderConfirmed {projectId, orderId, totalAmount, confirmedAt}` quand une commande passe à `CONFIRMED`
- **Appelle** (synchrone, OpenFeign) : `roadmap-service` `GET /api/projects/{id}` pour vérifier que le projet existe avant de créer un fournisseur ou une commande (proposition de Badis pour que chaque service ait un appel synchrone : voir `AGENTS.md`, section 5)

## État
Conception validée (validation 1). Le code Spring Boot sera ajouté dans ce dossier (`pom.xml`, `src/`).
