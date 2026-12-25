# Composants d'interface

Les dossiers button, input, label, skeleton, badge, card, table, separator, dialog et utils sont copiés depuis les templates officiels de `@spartan-ng/cli 1.11.3` (projet spartan-ng/spartan, licence MIT). Seul l'alias d'import est adapté à `@ui`. Le comportement accessible vient de `@spartan-ng/brain` ; les styles `.spartan-*` sont personnalisés dans `src/styles.css`.

Le composant toast est local. Les icônes utilisent le package officiel actuel `@lucide/angular`, compatible Angular 22, qui remplace l'ancien `lucide-angular` du plan. Sources : https://www.spartan.ng/documentation/installation et https://lucide.dev/guide/angular/getting-started.

Importez par exemple `HlmButton` depuis `@ui/button` et utilisez `<button hlmBtn>`. Préservez les libellés, les états désactivés et le focus visible. Les variantes et tokens sont décrits dans DESIGN.md à la racine.
