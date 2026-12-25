---
name: EntrepreneurTN
description: Un espace de travail sobre pour retrouver ses projets et suivre leurs étapes.
colors:
  background: "#f8f9f6"
  surface: "#fff"
  foreground: "#202b25"
  accent: "#205c46"
  accent-hover: "#174b38"
  accent-soft: "#eaf2ec"
  muted: "#616e65"
  subtle: "#f0f3ee"
  border: "#dce3da"
  danger: "#a8312b"
  danger-soft: "#fff1ed"
  warning: "#785512"
  warning-soft: "#fff5dc"
  navigation-background: "#f2f5ef"
  navigation-hover: "#e8eee4"
  navigation-active: "#e1ecdf"
  field-border: "#cdd7cb"
  field-border-hover: "#9eaf9f"
  section-background: "#fafbf8"
typography:
  headline:
    fontFamily: "'Public Sans Variable', sans-serif"
    fontSize: "clamp(26px, 3vw, 32px)"
    fontWeight: 650
    lineHeight: 1.25
    letterSpacing: "-0.025em"
  title:
    fontFamily: "'Public Sans Variable', sans-serif"
    fontSize: "19px"
    fontWeight: 620
    lineHeight: 1.4
    letterSpacing: "-0.015em"
  subtitle:
    fontFamily: "'Public Sans Variable', sans-serif"
    fontSize: "15px"
    fontWeight: 650
    lineHeight: 1.4
  body:
    fontFamily: "'Public Sans Variable', sans-serif"
    fontSize: "14px"
    lineHeight: 1.55
  label:
    fontFamily: "'Public Sans Variable', sans-serif"
    fontSize: "13px"
    fontWeight: 600
  caption:
    fontFamily: "'Public Sans Variable', sans-serif"
    fontSize: "12px"
  status:
    fontFamily: "'Public Sans Variable', sans-serif"
    fontSize: "11px"
    fontWeight: 550
    lineHeight: 1.5
rounded:
  status: "5px"
  control: "0.5rem"
  panel: "12px"
  notification: "10px"
spacing:
  icon: "8px"
  compact: "12px"
  control: "16px"
  section: "24px"
  form: "22px"
  large: "28px"
  page: "40px"
components:
  button-primary:
    backgroundColor: "{colors.accent}"
    textColor: "{colors.surface}"
    rounded: "{rounded.control}"
    padding: "9px 16px"
    typography: "{typography.label}"
  button-primary-hover:
    backgroundColor: "{colors.accent-hover}"
    textColor: "{colors.surface}"
  button-outline:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.foreground}"
    rounded: "{rounded.control}"
    padding: "9px 16px"
    typography: "{typography.label}"
  button-ghost:
    backgroundColor: "transparent"
    textColor: "{colors.muted}"
    rounded: "{rounded.control}"
    padding: "9px 16px"
    typography: "{typography.label}"
  button-link:
    backgroundColor: "transparent"
    textColor: "{colors.accent}"
    padding: "9px 0"
    typography: "{typography.label}"
  input:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.foreground}"
    rounded: "{rounded.control}"
    padding: "10px 12px"
    width: "100%"
  card:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.foreground}"
    rounded: "{rounded.panel}"
    padding: "24px"
  navigation:
    textColor: "{colors.muted}"
    rounded: "{rounded.control}"
    padding: "12px 14px"
  status-neutral:
    backgroundColor: "{colors.subtle}"
    textColor: "{colors.muted}"
    rounded: "{rounded.status}"
    padding: "3px 8px"
    typography: "{typography.status}"
  toast:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.foreground}"
    rounded: "{rounded.notification}"
    padding: "15px 16px"
---

# Design System: EntrepreneurTN

## Overview

**Creative North Star: "Le registre des projets"**

Un espace de travail calme, lisible et précis : le fond blanc cassé accueille des surfaces blanches, une encre sombre et un vert profond. La personnalité réside dans les séparations fines, les alignements et la continuité entre liste de projets, formulaires et étapes, plutôt que dans des effets décoratifs.

Public Sans auto-hébergée porte une hiérarchie compacte. Les actions gardent des libellés français directs ; la couleur renforce un état ou une action sans remplacer le texte. Cette description est extraite du système effectivement construit, conformément au monde retenu dans le contrat de direction.

**Key Characteristics:**
- Palette claire légèrement végétale et accent vert profond.
- Titres compacts, métadonnées discrètes, chiffres tabulaires.
- Conteneurs bordés et plats ; ombre réservée à la notification flottante.
- Navigation persistante sur ordinateur, panneau modal sur mobile.

Sources : `Frontend/src/styles.css`, composants sous `Frontend/src/app/`, `PRODUCT.md` et contrat `.impeccable/surfaces/frontend-src-app.md`. Captures examinées : `Documentation/Plan-equipe/preuves/frontend/feuille-de-route-1440.png` et `projets-390.png`. Les captures illustrent une démonstration ; leurs données ne constituent pas des contenus ou statistiques à reproduire. Le thème clair est la référence documentée : des variables `.dark` existent dans le CSS, mais aucune commande de thème ni capture sombre n'a été vérifiée ici.

## Colors

La palette associe un vert d'action à des neutres chauds légèrement teintés ; les valeurs normatives sont dans le frontmatter.

### Primary
- **Vert profond** (`accent`) : actions principales, liens, progression et étapes terminées.
- **Vert dense** (`accent-hover`) : survol des actions et liens.
- **Vert diffus** (`accent-soft`) : sélection de type de projet, succès, avatars et halo des champs.

### Neutral
- **Papier clair** (`background`) et **Blanc de surface** (`surface`) : fond général puis panneaux et formulaires.
- **Encre végétale** (`foreground`) : titres et contenu ; **Gris sauge** (`muted`) : aide, métadonnées et placeholders.
- **Voile léger** (`subtle`) et **Ligne douce** (`border`) : fonds secondaires, pistes de progression et séparations.
- Les trois couleurs `navigation-*` distinguent le panneau, le survol et la destination active. `section-background` sépare les en-têtes de tableau et de domaine.
- `field-border` et `field-border-hover` renforcent les champs sans les confondre avec les bordures des panneaux.

Les erreurs utilisent `danger` sur `danger-soft`, les indisponibilités et avertissements `warning` sur `warning-soft`. Ce sont des rôles sémantiques, pas des accents de décoration. Les badges associent toujours couleur et libellé.

**The État lisible Rule.** Un état doit rester identifiable par son texte ou son contrôle, même sans sa couleur.

## Typography

**Body Font:** Public Sans Variable, repli sans-serif ; même famille pour les titres et commandes. Chargement local via `@fontsource-variable/public-sans`.

### Hierarchy
- **Headline** : titre de page fluide ; voir le rôle `headline` du frontmatter.
- **Title** : intertitres ; **Subtitle** : titres de groupes et composants.
- **Body** : texte courant ; les descriptions de page et plusieurs aides se limitent à environ (65ch).
- **Label** : libellés de champs et boutons ; **Caption** : aides et métadonnées ; **Status** : badges et petits indicateurs.

Les titres de panneaux sont parfois ajustés entre (15px) et (18px). Le titre du volet d'authentification est fluide entre (28px) et (38px), avec une graisse (550) ; ce traitement reste propre à cette surface. Les progressions et montants utilisent des chiffres tabulaires. Le pourcentage dans une ligne de progression reste insécable.

## Layout

La coquille utilise une colonne latérale fixe (232px) et une zone de travail flexible avec `minmax(0, 1fr)`. Le contenu est centré, limité à (1280px), avec un retrait de page (38px 40px 64px). L'en-tête reste collé en haut, hauteur minimale (76px). Les espacements structurants sont (16px), (22px), (24px), (28px) et (40px), selon la densité des groupes.

À (1150px) et moins, la navigation passe à (216px), les retraits horizontaux à (28px), les colonnes d'aide et de bilan passent sous le contenu principal et certaines colonnes de tableau disparaissent. À (800px) et moins, la navigation latérale cède la place à un `dialog` de (280px), limité à (90vw). Le contenu devient une colonne avec des retraits (28px 20px 48px), les titres et actions se superposent et les formulaires passent sur une colonne.

Le tableau garde les informations essentielles sur mobile ; les onglets de projet peuvent défiler horizontalement. Les noms longs se replient plutôt que d'élargir la page. Les formulaires d'authentification sont limités à (410px), avec un volet vert sur ordinateur et une marque au-dessus du formulaire sur mobile.

## Elevation & Depth

Le système est plat au repos : surfaces blanches et lignes fines créent les groupes. Seule la notification flottante porte une ombre ambiante (`0 6px 24px #1d342417`). Le panneau mobile emploie un voile (`#12251c66`). Le halo de focus des champs (`0 0 0 3px var(--accent-soft)`) exprime l'interaction, pas une élévation.

**The Surface calme Rule.** Garder les panneaux ordinaires plats ; réserver l'ombre au retour flottant déjà établi.

Les boutons héritent de la transition Tailwind `transition-all`. La barre de progression anime sa largeur pendant (180ms), avec `ease-out`. En mouvement réduit, les animations et transitions sont ramenées à (0.01ms), sans défilement animé.

## Shapes

Angles légèrement arrondis : commandes selon `control`, panneaux selon `panel`, badges selon `status`, notifications selon `notification`. Les bordures ordinaires font (1px). Les marqueurs d'étape et avatars sont circulaires. L'état vide emploie une bordure pointillée et un pictogramme contenu ; les panneaux de données restent sobres.

## Components

### Buttons

Action principale verte, texte blanc, hauteur minimale (42px), espacement interne défini dans le frontmatter. Le bouton de contour sert aux actions telles que Réessayer ou Actualiser ; le bouton discret aux actions de ligne ; le lien aux destinations secondaires. Le petit format réduit la hauteur minimale à (36px). Un bouton désactivé est atténué (opacité 0.55). Le focus visible utilise un contour vert (3px), décalé de (3px). Le code propose d'autres variantes mais elles ne deviennent pas des références tant qu'elles ne sont pas utilisées dans les parcours documentés.

### Cards / Containers

Surfaces blanches, bordure douce et angles de panneau ; le conteneur générique reçoit l'espacement `section`. Les formulaires emploient (28px), puis (22px) sur mobile. Les domaines d'étapes utilisent un en-tête légèrement teinté et des lignes séparées. Aucun survol en relief.

### Inputs / Fields

Champ blanc bordé, hauteur minimale (44px), texte et placeholder avec les rôles de couleur dédiés. Au survol, la bordure se renforce ; au focus, elle devient verte avec halo et contour visible (2px), décalé de (2px). Un champ invalide reçoit une bordure rouge et un message textuel associé. Le textarea est redimensionnable verticalement, hauteur minimale (132px). Les contrôles de sélection de statut restent natifs.

### Chips

Les badges sont des libellés compacts, bordés, non assimilés à des boutons. Les tons neutre, succès et avertissement s'appuient sur les paires sémantiques du système. L'état reste écrit.

### Navigation

Liens de navigation arrondis, pictogrammes Lucide en SVG au trait (1.75), libellés visibles. Le lien actif associe un fond vert clair, une graisse (650) et `aria-current="page"`. Le volet mobile reprend ces destinations dans un dialogue avec bouton de fermeture. Le lien d'évitement devient visible au clavier. Les onglets du projet soulignent l'onglet courant ; les domaines non disponibles portent « À venir » et restent désactivés.

### Progression et étapes

Une barre native `progress`, haute de (6px) dans les listes et de (8px) dans le résumé, accompagne un libellé numérique. Les pourcentages restent sur une ligne. Les étapes associent cercle, texte, description et sélection native du statut ; l'erreur d'enregistrement reste près de l'étape. Les descriptions et valeurs sont issues des données, jamais générées pour remplir une capture.

### Retours et états

La notification en bas à droite est unique : une nouvelle remplace la précédente. Succès pendant (3000ms), erreur pendant (6500ms), fermeture manuelle possible et annonce `aria-live="polite"`. Les erreurs de champ et d'étape restent locales. Chargement, état vide et erreur de chargement ont leurs composants propres ; l'erreur propose Réessayer. Les domaines juridique, finance, marketing et fournisseurs ne sont pas présentés comme des fonctionnalités complètes : leurs écrans restent des squelettes d'intégration.

## Do's and Don'ts

### Do:
- **Do** conserver la famille Public Sans et les rôles de couleur extraits du code.
- **Do** associer texte, couleur et focus visible aux états des contrôles.
- **Do** garder les pourcentages insécables et les noms de projets repliables.
- **Do** utiliser la navigation modale et les formulaires sur une colonne aux dimensions mobiles établies.

### Don't:
- **Don't** ajouter d'ombres aux panneaux ordinaires.
- **Don't** inventer des chiffres, des étapes ou des fonctionnalités pour meubler une surface.
- **Don't** remplacer les erreurs locales par une notification temporaire seule.
- **Don't** traiter les variables sombres non revues comme une variante visuelle validée.
