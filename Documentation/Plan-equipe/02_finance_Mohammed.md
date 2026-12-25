# Plan : finance-service (Mohammed)

Lire d'abord `README.md` de ce dossier et `AGENTS.md`. Ta branche `Finance-service` est fonctionnelle (17 tests). Cette phase : **migrer vers PostgreSQL**, ajouter Docker et tes écrans.

## 1. Migration vers PostgreSQL (le plus important)
Pourquoi (à savoir défendre) : argent, donc ACID ; `NUMERIC(12,3)` exact ; contraintes dans la base ; agrégats du bilan. Détails dans `README.md`, section 3.

À faire, dans `Backend/finance-service` :
1. `pom.xml` : remplacer `mysql-connector-j` par `org.postgresql:postgresql` (scope `runtime`).
2. `application.properties` (main) : URL `jdbc:postgresql://localhost:5433/finance_db`, utilisateur `app`, mot de passe `app` (la base `finance_db` est créée dans le conteneur `postgres` au premier démarrage, plus de `createDatabaseIfNotExist`). Dans Docker, ces valeurs sont surchargées par variables d'environnement.
3. Si tu gardes tes tests automatiques : passer H2 en `MODE=PostgreSQL` dans `src/test/resources/application.properties` (facultatif, le cours n'en demande pas).
4. Ajouter des **contraintes en base**, c'est tout l'intérêt du choix : `CHECK (amount > 0)` sur les transactions et apports, `CHECK` sur les statuts, `NOT NULL`, clé étrangère entre `invoice_lines` et `invoices`. Le plus propre : des migrations **Flyway** (`V1__schema.sql`), avec `spring.jpa.hibernate.ddl-auto=validate`. Dans ce cas, garder les migrations en SQL portable (elles doivent aussi passer sur H2) ou utiliser une base PostgreSQL de test.
5. Vérifier à la main : types (`NUMERIC(12,3)`), noms de colonnes (`date` est accepté par PostgreSQL), et que le bilan renvoie les mêmes chiffres qu'avant.
6. Vérifier à la main via Swagger, avec le conteneur PostgreSQL démarré.

## 2. Dockerfile
- Copie `Backend/service-template/Dockerfile` et `.dockerignore` dans ton dossier (port `8084`).
- Le bloc `finance-service` (profil `finance`) et la base `finance_db` (conteneur `postgres`) sont **déjà préparés** dans `docker-compose.yml` : ils démarrent dès que ton `Dockerfile` existe.
- **Critère** : `docker compose --profile apps --profile finance up -d --build` : ton service est UP dans Eureka et parle à PostgreSQL.

## 3. Écrans (onglet « Finance » d'un projet)
Dossier : `Frontend/src/app/features/finance/` (squelette fourni).
1. **Bilan** (en-tête de l'onglet) : revenus, dépenses, solde (`GET /api/projects/{id}/summary`), montants en dinars avec 3 décimales formatées, solde négatif visuellement distinct.
2. **Factures** : liste filtrable par statut, création (lignes dynamiques, total calculé affiché avant envoi **à titre indicatif** : le total officiel vient du serveur), changement de statut avec les seules transitions autorisées proposées. Passer à `SENT` déclenche `InvoiceIssued` : la feuille de route avance.
3. **Transactions** : liste par période (`from`, `to`), ajout d'un revenu ou d'une dépense.
4. **Capital** : liste des apports et capital total, ajout d'un apport (CASH ou IN_KIND).
5. Gérer : 400 (montant invalide, messages en français), 403, 409 (transition interdite), liste vide, chargement.

## 4. Point ouvert avec Khaled
`OrderConfirmed` ne contient pas l'utilisateur propriétaire : demandez à supplier d'ajouter `ownerId` (le `sub` du JWT) dans `data`. Voir le README de ton service.

## 5. Tests et fin
- Tests à la main via Swagger et Postman (pas de tests automatiques exigés).
- Démonstration : créer une facture, l'envoyer, voir l'étape de la feuille de route avancer, voir le bilan.
- Pour l'oral : PostgreSQL et ses arguments, les contraintes en base, sync (roadmap appelle ton bilan), async (`InvoiceIssued` publié, `OrderConfirmed` reçu).
