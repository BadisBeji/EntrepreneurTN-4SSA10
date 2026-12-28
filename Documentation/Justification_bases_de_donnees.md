# Choix des bases de données

La plateforme utilise trois moteurs : MySQL 8.4, PostgreSQL 17 et MongoDB 8. Chaque service dispose de son propre conteneur de base et de ses données. Les identifiants de projet et d'utilisateur traversent les API et événements ; ils ne constituent pas des clés étrangères vers une autre base.

| Service | Choix | Données |
|---|---|---|
| roadmap | MySQL | projets, étapes, événements déjà traités |
| legal | MySQL | catalogue, documents requis, suivis |
| marketing | MySQL | concurrents, observations, campagnes |
| funding | MySQL | programmes de financement, candidatures, événements déjà traités ; implémentation par Abdelkader |
| user | PostgreSQL | téléphone, entreprise, région, biographie ; clé `sub` Keycloak |
| finance | PostgreSQL | factures, transactions, apports au capital ; migration par Mohammed |
| supplier | MongoDB | fournisseurs et commandes avec leurs lignes ; implémentation par Khaled |

## MySQL pour roadmap, legal, marketing et funding

Ces domaines manipulent des relations explicites : un projet possède des étapes, une démarche des documents requis, un concurrent des observations. Les tables, contraintes et requêtes SQL conviennent à ces parcours. Les implémentations existantes utilisent déjà JPA et MySQL ; leur conservation limite la réécriture et permet de concentrer la phase 2 sur Docker et l'interface.

Le choix ne repose pas sur l'absence de transactions : InnoDB offre bien des mécanismes transactionnels et des contraintes relationnelles. La cohérence d'un projet et de ses étapes est traitée dans sa propre base, sans transaction englobant les autres services. Voir la [documentation InnoDB](https://dev.mysql.com/doc/refman/8.4/en/innodb-introduction.html).

PostgreSQL conviendrait également, mais un changement de moteur n'apporterait pas de besoin métier supplémentaire démontré dans ces trois domaines. MongoDB imposerait de reconsidérer les relations et requêtes sans bénéfice identifié pour ces données déjà structurées.

## PostgreSQL pour finance et user

Pour finance, les montants demandent une représentation décimale exacte : `BigDecimal` côté Java et `NUMERIC(12,3)` côté base, avec trois décimales pour les millimes. PostgreSQL fournit ce type exact, les transactions et les outils SQL pour les bilans et agrégations. La [documentation des types numériques](https://www.postgresql.org/docs/17/datatype-numeric.html) distingue ces décimaux des flottants inexacts.

Les contraintes de montant, les liens facture et lignes, les règles de statut et l'idempotence des dépenses issues de `OrderConfirmed` doivent être conservés ou renforcés dans la migration du service finance. Le conteneur PostgreSQL est préparé ; cette migration métier reste au propriétaire du service. MySQL aurait aussi pu gérer ces montants correctement : PostgreSQL constitue ici un choix cohérent pour les exigences d'intégrité et la diversité technologique demandée, sans prétendre à une supériorité universelle.

Pour user-service, un profil est un ensemble de champs structurés identifié par l'UUID Keycloak. La clé primaire garantit un profil par utilisateur. Flyway crée le schéma, Hibernate le valide et la transaction de création ou mise à jour évite les doublons lors de premières écritures concurrentes. Ce parcours est implémenté et testé sur PostgreSQL 17. Les comptes, mots de passe et rôles restent dans Keycloak ; aucune copie de ces secrets ne figure dans `user_db`.

## MongoDB pour supplier

Une commande fournisseur est un agrégat qui se consulte et évolue avec ses lignes. Un document peut contenir l'en-tête et ces lignes ; la lecture n'exige alors pas une jointure pour reconstruire la commande. Les fournisseurs peuvent aussi présenter des attributs variables, par exemple contacts, certifications et conditions de livraison. Cette organisation justifie le modèle documentaire.

MongoDB garantit l'atomicité d'une écriture portant sur un document, y compris plusieurs champs de ce document. Cela correspond à une mise à jour de commande lorsqu'elle est stockée comme un agrégat. Les opérations sur plusieurs documents exigent une stratégie explicite ; le modèle documentaire ne dispense ni de validation ni d'index. Voir la [documentation sur l'atomicité](https://www.mongodb.com/docs/manual/core/write-operations-atomicity/).

Une solution SQL resterait possible, avec tables de commandes et de lignes, et éventuellement des attributs JSON. MongoDB est retenu pour cet agrégat et pour couvrir un troisième moteur avec une justification métier. Le service supplier doit publier `OrderConfirmed` via RabbitMQ ; finance crée ensuite sa propre dépense, sans lecture directe de MongoDB. Le code et sa démonstration restent à la charge de Khaled.

## Démonstration et limites

Le compose démarre les six bases avec des volumes persistants et des contrôles de santé. Les données user et roadmap ont été vérifiées après recréation des conteneurs. Les comptes ajoutés à la main dans Keycloak sont éphémères dans le mode de développement retenu ; leurs données applicatives peuvent donc persister après disparition de l'identité. Cette limite doit être expliquée à l'oral.

La diversité des bases reste subordonnée aux frontières des services. Aucun service n'ouvre une connexion vers la base d'un collègue. Les interactions synchrones utilisent OpenFeign et Eureka ; les conséquences asynchrones passent par les événements définis dans AGENTS.md.
