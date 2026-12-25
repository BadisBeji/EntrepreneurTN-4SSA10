# Frontend EntrepreneurTN

Application Angular 22 standalone, TypeScript 6, signals et routes paresseuses. Tailwind 4, primitives Spartan Brain et composants Helm copiés dans `src/app/ui/`. Police Public Sans auto-hébergée, icônes du package officiel `@lucide/angular`. Versions exactes dans `package-lock.json`.

## Lancer

Node compatible : `^22.22.3`, `^24.15.0` ou `>=26`. Depuis ce dossier :

```powershell
npm ci
npm start
```

Application sur http://localhost:4200, Gateway sur http://localhost:8888. **Le frontend ne tourne pas dans Docker** (comme sur le schéma du prof) : lancer d'abord le back, puis `npm start` ici.

```powershell
docker compose --profile apps up -d --build --wait --wait-timeout 300
```

Compte importé : `entrepreneur.test@entrepreneurtn.tn` / `Entre#2026`. L'inscription crée un compte réel Keycloak. Les quatre applications métier des collègues restent à intégrer ; leurs onglets sont préparés et désactivés dans la navigation.

## Routes et écrans

| Route | Fonction |
|---|---|
| `/connexion`, `/inscription` | Validation, affichage du mot de passe, erreurs et état d'envoi |
| `/` | Projets réels et progression parallèle, avec repli par projet |
| `/projets` | Liste et recherche locale |
| `/projets/nouveau` | Création INDIVIDUEL, SOCIETE ou STARTUP |
| `/projets/:projectId/feuille-de-route` | Étapes par domaine, statut optimiste et restauration après erreur, bilan dégradé si finance indisponible |
| `/profil` | Identité, rôles et édition du profil PostgreSQL |
| `/projets/:projectId/{juridique,finance,marketing,fournisseurs}` | Squelettes sans appel API |

Le shell fournit compte, déconnexion, navigation clavier et menu mobile. Les écrans traitent chargement par squelettes, vide, erreur avec reprise et réussite. [Captures réelles à 1440 et 390 px](../Documentation/Plan-equipe/preuves/frontend/).

## Authentification

Toutes les API passent par `API_BASE_URL`, issu de `src/environments/`. L'access token reste en mémoire ; le refresh token est dans `sessionStorage` pour restaurer la session après rechargement dans cet onglet. Rien dans `localStorage`. Ce compromis limite la persistance mais ne protège pas le refresh token d'un script exécuté dans la page. Une architecture BFF avec cookie HttpOnly demanderait un composant supplémentaire.

Après 401, les appels simultanés partagent un renouvellement et chaque requête est rejouée au plus une fois. Une réponse arrivée après déconnexion ne rétablit pas l'ancienne session. Un renouvellement refusé efface la session et renvoie vers la connexion avec une explication. La destination `retour` est limitée aux routes internes. Les routes publiques d'authentification et les URL étrangères ne reçoivent pas de Bearer.

Les rôles du JWT servent à l'affichage ; Gateway et services contrôlent les autorisations. Une garde Angular n'est pas un contrôle serveur. Le propriétaire n'est jamais envoyé par un formulaire : le backend utilise le `sub` du jeton.

## Organisation et collègues

```text
src/app/core/          auth, intercepteurs HTTP, configuration
src/app/layout/        shell, navigation, barre supérieure
src/app/shared/        états, icônes, notifications, présentation
src/app/ui/            composants Helm copiés et adaptés
src/app/features/      auth, home, projects, profile
                      legal, finance, marketing, suppliers
```

Les types de Badis suivent les contrats user et roadmap. Les collègues disposent de routes, types, méthodes API TODO et README : 5 opérations legal, 9 finance, 7 marketing et 6 supplier. Pour brancher un domaine, suivre son README, implémenter les méthodes et écrans, puis activer l'onglet du shell projet.

`tools/generate-domain-contracts.py` a préparé ces 27 opérations depuis leurs OpenAPI, sans modifier leurs services. Python et PyYAML sont nécessaires uniquement pour cette génération. Ne pas relancer le générateur sur un domaine déjà implémenté : il réécrit ses squelettes.

Le [système visuel](../DESIGN.md) et le [contexte produit](../PRODUCT.md) décrivent les règles communes. Les tokens sombres sont préparés ; aucun sélecteur de thème n'est livré ni testé.

## Vérifier

```powershell
npm run lint
npm test
npm run build
npm run format:check
```

41 tests unitaires : authentification, refresh partagé, courses de session, gardes, intercepteurs, API, formulaires et retour arrière d'une étape. Sortie de production : `dist/entrepreneurtn/browser/`.

Avec le profil `apps` sain :

```powershell
npx playwright install chromium
npm run test:e2e
```

Quatre scénarios réels : inscription → connexion → projet → feuille de route → profil → rechargement → déconnexion ; refresh expiré ; service indisponible ; deux 401 partageant un refresh Keycloak. Ils contrôlent aussi débordements, erreurs navigateur et origine des appels API, produisent les captures et nettoient uniquement leurs propres données. Docker et les identifiants de développement sont nécessaires au nettoyage. `PLAYWRIGHT_CHROMIUM_EXECUTABLE` permet d'utiliser un navigateur local existant.

## Dépendances

Ne pas utiliser `npm install --force` pour contourner une erreur de dépendances : corriger la version en cause. Si `ng` refuse de démarrer avec « The Angular CLI requires a minimum Node.js version », mettre Node à jour (24.15 ou plus récent).
