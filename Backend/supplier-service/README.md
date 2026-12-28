# supplier-service

Fournisseurs et commandes d'achat (B2B).

| | |
|---|---|
| Port | 8086 |
| Base de données | MongoDB 8 – `supplier_db` (conteneur `mongo`, port 27017, profil `supplier`) ; montants en `Decimal128` |
| Responsable | Khaled Khalil |
| Contrat d'API | [`openapi.yaml`](openapi.yaml) (à ouvrir dans https://editor.swagger.io) |

## Interactions
- **Appelle** (synchrone, OpenFeign) : `roadmap-service` `GET /api/projects/{id}` avant de créer un fournisseur ou une commande. Projet inconnu ou d'un autre compte : 404 ; roadmap arrêté : 503.
- **Publie** (asynchrone) : `OrderConfirmed {projectId, orderId, totalAmount, confirmedAt, ownerId}` quand une commande passe à `CONFIRMED`.
- **Consomme** (asynchrone) : `ProjectDeleted {projectId}`, qui efface les fournisseurs et commandes du projet.

## Règles
- Chaque donnée appartient à l'utilisateur du JWT (`ownerId`). Celles d'un autre compte répondent 404 ; un `ADMIN` voit tout.
- Le total est calculé par le serveur. Une commande utilise un fournisseur du même projet.
- Statuts : `DRAFT → CONFIRMED | CANCELLED`, `CONFIRMED → DELIVERED | CANCELLED`. Toute autre transition : 409.
- Annuler une commande déjà confirmée ne retire pas la dépense chez finance : aucun événement d'annulation n'existe dans le contrat de l'équipe.

## Publier `OrderConfirmed` sans le perdre
MongoDB sans replica set n'a pas de transaction sur plusieurs documents. Le statut et l'événement en attente (`eventPending`) sont donc écrits dans **le même document**, en une opération atomique (`findAndModify`, seulement si le statut est encore `DRAFT`). Chaque seconde, `OrderConfirmedPublisher` publie les événements en attente, attend la confirmation de RabbitMQ, puis efface `eventPending`. Si RabbitMQ est arrêté, ou si aucune file n'écoute encore `OrderConfirmed` (finance jamais démarré), l'événement reste en attente. Il garde toujours le même identifiant : finance ignore un éventuel doublon.

## Lancer
```powershell
# dans Docker, depuis la racine du dépôt
docker compose --profile apps --profile supplier up -d --build --wait
# ou MongoDB seul, puis le service depuis IntelliJ (MESSAGING_ENABLED=true pour RabbitMQ)
docker compose --profile apps --profile supplier up -d --wait mongo
```
`--profile supplier` seul est refusé par Compose : le service dépend d'Eureka, qui est dans le profil `apps`.
