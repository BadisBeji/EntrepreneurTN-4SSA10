# EntrepreneurTN

<!-- impeccable:product-schema 1 -->

## Platform

web

## Stack

Angular standalone et signals, Tailwind 4, Spartan UI, Spring Boot 3.5, Java 17, API Gateway, Eureka, Keycloak, RabbitMQ, Docker Compose. Choix imposés par Documentation/Plan-equipe/PLAN_CODEX_BADIS.md. L'utilisateur délègue l'exécution complète des quatre blocs restants le 21 décembre 2026.

## Users

Entrepreneurs et petites agences tunisiennes qui créent un projet et suivent les démarches nécessaires à leur activité. L'équipe du projet ESPRIT présente une démonstration locale sur une seule machine.

## Product Purpose

Regrouper la création de projets, leur feuille de route et le suivi juridique, financier, marketing et fournisseurs. L'utilisateur doit pouvoir s'inscrire, se connecter, créer un projet, suivre ses étapes et renseigner son profil depuis le navigateur.

## Operating Context

Interface de gestion en français, utilisée sur ordinateur et mobile. Le navigateur appelle exclusivement http://localhost:8888. Le frontend Docker est servi sur http://localhost:4200.

## Capabilities and Constraints

- Les routes et données viennent des contrats OpenAPI du dépôt ; aucune donnée métier inventée.
- Les identités et rôles ENTREPRENEUR et ADMIN viennent de Keycloak.
- Les informations complémentaires du profil sont conservées dans user-service et PostgreSQL.
- Les domaines juridique, finance, marketing et fournisseurs sont des onglets d'un projet. Ils restent des squelettes tant que les collègues n'ont pas construit leurs écrans.
- Tous les écrans gèrent chargement, absence de données, erreur et retour après une action réussie ; la coquille gère la session expirée.
- Accès clavier, focus visible, libellés, contrastes AA et mouvement réduit obligatoires.

## Brand Commitments

Nom EntrepreneurTN. Français naturel et précis. Le plan impose un fond blanc cassé chaud, un texte presque noir, un accent vert profond ou bleu-vert, une famille sans empattement auto-hébergée, une barre latérale fine et une densité de logiciel de gestion. Pas de faux chiffres ni slogans.

## Evidence on Hand

Contrats Backend/*/openapi.yaml, plan d'équipe et résultats des étapes 1 et 2. La pile Docker du socle est réellement testée. Aucun témoignage, chiffre commercial ou contenu promotionnel n'a été fourni.

## Product Principles

- Montrer les données réelles du projet et les actions disponibles.
- Garder le projet et ses prochaines étapes faciles à retrouver.
- Expliquer les indisponibilités sans perdre les données saisies.
- Préserver les frontières entre les services et le travail des collègues.
