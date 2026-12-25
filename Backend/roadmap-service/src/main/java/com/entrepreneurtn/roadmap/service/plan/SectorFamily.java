package com.entrepreneurtn.roadmap.service.plan;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Familles d'activite reconnues dans le secteur et la description saisis LIBREMENT par l'utilisateur.
 * La reconnaissance se fait par mots (sans accents, en debut de mot) : « Pâtisseries » reconnait « patisserie ».
 * Une activite peut appartenir a deux familles (ex. « boutique en ligne de cosmétiques » : commerce).
 */
public enum SectorFamily {

    RESTAURATION("Restauration et alimentation", "restaura", "cafe", "salon de the", "traiteur", "patisser",
            "boulanger", "snack", "fast food", "pizz", "cuisine", "glacier", "food truck"),
    COMMERCE("Commerce", "commerce", "boutique", "magasin", "vente", "revente", "epicerie", "e commerce",
            "ecommerce", "en ligne", "grossiste", "pret a porter", "vetement", "cosmetique", "librairie"),
    ARTISANAT("Artisanat", "artisan", "ceramique", "poterie", "couture", "bijou", "menuiserie", "tissage",
            "broderie", "maroquin", "cuir", "savon", "verre souffle", "tapis"),
    NUMERIQUE("Numérique et services intellectuels", "informatique", "logiciel", "application", "web", "site",
            "developpe", "digital", "numerique", "design", "graphis", "freelance", "saas", "data", "conseil",
            "consultant", "traduction", "redaction", "photographe", "video"),
    AGRICULTURE("Agriculture et pêche", "agricol", "agricult", "ferme", "elevage", "olive", "olivier", "datte",
            "apicult", "miel", "maraich", "peche", "aquacult", "serre", "bio"),
    TOURISME("Tourisme et hébergement", "touris", "hotel", "maison d hote", "gite", "agence de voyage", "guide",
            "excursion", "hebergement", "camping"),
    SANTE_BEAUTE("Santé, bien-être et beauté", "sante", "pharmac", "clinique", "cabinet medical", "kine",
            "dentaire", "beaute", "coiff", "esthetique", "spa", "massage", "parapharma"),
    TRANSPORT("Transport et logistique", "transport", "livraison", "logistique", "taxi", "demenage", "coursier"),
    FORMATION("Formation et éducation", "formation", "cours de", "cours particulier", "ecole", "education", "soutien scolaire", "coaching",
            "creche", "garderie", "enseigne"),
    BATIMENT_SERVICES("Bâtiment et services à domicile", "batiment", "btp", "construction", "renovation",
            "plomberie", "electricite", "peinture", "menage", "nettoyage", "jardinage", "climatisation"),
    IMPORT_EXPORT("Import et export", "import", "export", "douane", "negoce international");

    private final String label;
    private final List<String> keywords;

    SectorFamily(String label, String... keywords) {
        this.label = label;
        this.keywords = Arrays.stream(keywords).map(SectorFamily::normalize).toList();
    }

    public String label() {
        return label;
    }

    /** Au plus deux familles, les plus citees d'abord (a egalite, l'ordre de l'enum). */
    public static List<SectorFamily> detect(String... texts) {
        String text = " " + normalize(String.join(" ", Arrays.stream(texts).map(t -> t == null ? "" : t).toList())) + " ";
        Map<SectorFamily, Long> hits = Arrays.stream(values()).collect(Collectors.toMap(f -> f,
                f -> f.keywords.stream().filter(k -> text.contains(" " + k)).count()));
        long top = hits.values().stream().mapToLong(Long::longValue).max().orElse(0);
        // Une famille citee bien moins que la principale decrit souvent la clientele, pas l'activite :
        // « cafe et patisseries pour les touristes » est de la restauration, pas du tourisme.
        return Arrays.stream(values())
                .filter(f -> hits.get(f) > 0 && hits.get(f) * 2 >= top)
                .sorted(Comparator.comparing((SectorFamily f) -> -hits.get(f)).thenComparing(Enum::ordinal))
                .limit(2)
                .toList();
    }

    /** minuscules, sans accents ni ponctuation : « D'hôtes » devient « d hotes ». */
    public static String normalize(String value) {
        String noAccents = Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return noAccents.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
    }

    /** Vrai si l'expression apparait comme suite de mots entiers dans le texte. */
    static boolean containsWords(String text, String words) {
        return (" " + normalize(text) + " ").contains(" " + normalize(words) + " ");
    }
}
