# Plan : supplier-service (Khaled)

Lire d'abord `README.md` de ce dossier et `AGENTS.md`. Ton service n'est **pas encore codé** : on le code directement sur **MongoDB**. Prends `Backend/roadmap-service` et `Backend/legal-service` comme modèles de structure (packages, sécurité, erreurs, tests, événements).

## 1. Le service
Contrat : `Backend/supplier-service/openapi.yaml` (ne pas le contourner ; l'adapter si une route change). Port **8086**, nom Eureka `supplier-service`, base MongoDB `supplier_db`.
- **Fournisseurs** : création, consultation, liste par projet (`GET /api/projects/{id}/suppliers`).
- **Commandes d'achat** : création, consultation, changement de statut. **Passer à `CONFIRMED` publie `OrderConfirmed`** `{projectId, orderId, totalAmount, confirmedAt}` ; finance en fait une dépense.
- **Synchrone** : avant de créer un fournisseur ou une commande, appeler `roadmap-service` `GET /api/projects/{id}` (OpenFeign, JWT propagé, `FeignAuthConfig` à copier). 404 si le projet n'est pas accessible, 503 si roadmap est indisponible.
- **Propriétaire** : `ownerId` = `sub` du JWT, jamais lu dans le corps de la requête.
- **Événement** : ajoute `ownerId` dans `data` de `OrderConfirmed` (finance cloisonne ses données par utilisateur et en a besoin ; voir son README).

## 2. MongoDB : le modèle et les arguments
- Collection `suppliers` : un document par fournisseur (nom, contact, attributs libres).
- Collection `purchase_orders` : **un document par commande, avec ses lignes imbriquées** (`lines: [{label, quantity, unitPrice}]`). On lit et on met à jour une commande d'un bloc, sans jointure.
- Pourquoi MongoDB (à défendre) : la commande est un agrégat ; les fournisseurs ont des attributs variables ; la mise à jour d'un document est atomique, donc pas besoin de transaction multi-tables.
- `spring-boot-starter-data-mongodb`, `MongoRepository`. Montants : `Decimal128` / `BigDecimal`, jamais `double`.

## 3. Le point délicat : l'événement atomique
MongoDB autonome n'a pas de transaction sur plusieurs documents. Il faut quand même **ne publier `OrderConfirmed` qu'une fois** et ne pas le perdre. Approche conseillée :
1. Faire la transition avec une mise à jour **conditionnelle atomique** (`findAndModify` : « passe à `CONFIRMED` seulement si le statut actuel est `PENDING` »). Si rien n'est modifié : 409, et on ne publie pas.
2. Écrire dans **le même document** un champ `eventPending` (id de l'événement, date). Un petit planificateur publie ensuite sur RabbitMQ, attend la confirmation du broker, puis efface le champ. Comme pour marketing (table des événements en attente), mais sans transaction.
3. Un RabbitMQ en panne ne fait pas échouer la requête : l'événement partira au retour.

## 4. Tests (`mvn test` sans infrastructure)
Pas de MongoDB démarré dans `mvn test` : repository simulé (Mockito) pour la logique et le contrôleur avec JWT simulé. Un test d'intégration contre une vraie base peut exister s'il est marqué à part (`@Tag("integration")`, nécessite Docker) et exclu du `mvn test` par défaut.
Cas à couvrir : création (201), validation (400), sans token (401), projet inconnu (404), roadmap en panne (503), transitions interdites (409), une seule publication d'événement.

## 5. Dockerfile
Copie `Backend/service-template/Dockerfile` et `.dockerignore` (port `8086`). Le bloc `supplier-service` (profil `supplier`) et le conteneur `mongo` (base `supplier_db`) sont **déjà préparés** dans `docker-compose.yml` : ils démarrent dès que ton `Dockerfile` existe. Critère : le service est UP dans Eureka et confirme une commande qui crée une dépense chez finance.

## 6. Écrans (onglet « Fournisseurs » d'un projet)
Dossier : `Frontend/src/app/features/suppliers/` (squelette fourni).
1. **Fournisseurs** : liste, ajout, détail.
2. **Commandes d'achat** : création avec lignes dynamiques (total calculé indicatif), changement de statut, confirmation explicite (action qui crée une dépense).
3. Gérer : 400, 404, 409, 503, liste vide, chargement.

## 7. Pour l'oral
Pourquoi MongoDB, comment l'événement reste atomique sans transaction, sync (roadmap), async (`OrderConfirmed` publié et consommé par finance).
