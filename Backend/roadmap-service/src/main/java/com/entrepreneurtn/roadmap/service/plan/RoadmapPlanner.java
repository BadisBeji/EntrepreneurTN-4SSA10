package com.entrepreneurtn.roadmap.service.plan;

import com.entrepreneurtn.roadmap.client.LegalClient.ProcedureDto;
import com.entrepreneurtn.roadmap.domain.Project.LegalForm;
import com.entrepreneurtn.roadmap.domain.Project.Type;
import com.entrepreneurtn.roadmap.domain.Step.Domain;
import com.entrepreneurtn.roadmap.domain.Step.Phase;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.entrepreneurtn.roadmap.service.plan.StepTemplate.step;

/**
 * Construit la feuille de route d'un projet tunisien.
 * 1. Cadrage commun (offre, marche, budget, choix du statut).
 * 2. Parcours de creation selon la forme juridique : auto-entrepreneur, entreprise individuelle (patente),
 *    SUARL ou SARL, avec le label Startup en plus pour une startup.
 * 3. Etapes propres au secteur et a l'activite, reconnus dans le texte libre (SectorFamily).
 * 4. Lancement et croissance.
 * Les demarches du catalogue de legal-service sont reliees aux etapes equivalentes (refId) au lieu d'etre dupliquees.
 *
 * Les montants, delais et regles viennent de sources publiques (presse economique, idaraty.tn, startup.gov.tn,
 * finances.gov.tn) et sont marques « a confirmer » : ils peuvent changer, l'utilisateur doit les verifier.
 */
@Component
public class RoadmapPlanner {

    public record PlanRequest(Type type, LegalForm legalForm, String name, String sector, String activity,
                              String region) {
    }

    /** Codes utilises par les evenements asynchrones : ne pas les renommer. */
    public static final String FIRST_INVOICE = "L_FACTURE";
    public static final String FIRST_CAMPAIGN = "L_CAMPAGNE";

    public List<StepTemplate> plan(PlanRequest request, List<ProcedureDto> catalogue) {
        LegalForm form = request.legalForm() != null ? request.legalForm() : LegalForm.defaultFor(request.type());
        List<SectorFamily> families = SectorFamily.detect(request.sector(), request.activity(), request.name());

        List<StepTemplate> steps = new ArrayList<>();
        steps.addAll(cadrage(request, form, families));
        String anchor = switch (form) {
            case AUTO_ENTREPRENEUR -> autoEntrepreneur(steps);
            case ENTREPRISE_INDIVIDUELLE -> entrepriseIndividuelle(steps);
            case SUARL, SARL -> societe(steps, form);
        };
        if (request.type() == Type.STARTUP) {
            startup(steps);
        }
        boolean authorizationStep = false;
        for (SectorFamily family : families) {
            authorizationStep |= sector(steps, family, anchor, request);
        }
        if (!authorizationStep) {
            steps.add(step("GE_AUTORISATION", Phase.CREATION, Domain.LEGAL,
                    "Vérifier si votre activité demande une autorisation")
                    .desc("Certaines activités restent soumises à autorisation ou à un cahier des charges.")
                    .details("La liste des activités soumises à autorisation est fixée par décret (2018-417), "
                                    + "et des activités en ont été retirées en 2022 au profit de cahiers des charges.",
                            "Recherchez votre activité exacte dans les textes publiés au JORT, ou auprès du ministère de tutelle.",
                            "Si un cahier des charges s'applique, signez-le et gardez-en une copie avec vos documents.")
                    .authority("Ministère de tutelle de l'activité").verify().after(anchor).build());
        }
        lancement(steps, anchor, request, families);

        steps = linkCatalogue(steps, catalogue == null ? List.of() : catalogue, anchor, form);
        return order(steps);
    }

    /** Familles reconnues, en clair : affichees a l'utilisateur pour qu'il voie sur quoi le plan s'appuie. */
    public List<String> detectedSectors(String name, String sector, String activity) {
        return SectorFamily.detect(sector, activity, name).stream().map(SectorFamily::label).toList();
    }

    // ------------------------------------------------------------------ 1. cadrage

    private List<StepTemplate> cadrage(PlanRequest r, LegalForm form, List<SectorFamily> families) {
        String activite = r.activity() == null || r.activity().isBlank() ? r.sector() : r.activity();
        List<StepTemplate> list = new ArrayList<>();
        list.add(step("C_OFFRE", Phase.CADRAGE, Domain.MARKETING, "Formuler votre offre et votre clientèle")
                .desc("Décrire en une phrase ce que vous vendez, à qui, et pourquoi on vous choisira.")
                .detail("Votre activité : « " + activite + " ».")
                .details("Listez les trois besoins principaux de vos futurs clients.",
                        "Choisissez une clientèle prioritaire (particuliers, entreprises, touristes…).",
                        "Écrivez votre promesse en une phrase simple, sans jargon.")
                .days(3).build());
        list.add(step("C_MARCHE", Phase.CADRAGE, Domain.MARKETING, "Étudier le marché et la concurrence")
                .desc("Vérifier qu'il existe une demande et comprendre les concurrents avant d'investir.")
                .detail(r.region() == null || r.region().isBlank() ? null
                        : "Commencez par votre zone : " + r.region() + ".")
                .details("Relevez au moins cinq concurrents : prix, emplacement, avis des clients.",
                        "Interrogez une dizaine de clients potentiels sur leurs habitudes d'achat.",
                        "Notez ce qui manque chez les concurrents : c'est votre point d'entrée.")
                .days(7).after("C_OFFRE").build());
        list.add(step("C_BUDGET", Phase.CADRAGE, Domain.FINANCE, "Chiffrer le budget de démarrage")
                .desc("Savoir combien il faut pour démarrer et tenir les premiers mois.")
                .details("Investissements : matériel, aménagement du local, premier stock.",
                        "Frais de création et d'immatriculation (voir les étapes juridiques).",
                        "Charges des trois premiers mois : loyer, salaires, abonnements, cotisations.",
                        "Sources de financement : apport personnel, famille, microcrédit, banque.")
                .days(5).after("C_OFFRE").build());
        list.add(step("C_STATUT", Phase.CADRAGE, Domain.LEGAL, "Confirmer votre statut juridique")
                .desc("Votre plan suit le statut « " + label(form) + " ». Vérifiez que c'est le bon avant de déposer un dossier.")
                .details("Auto-entrepreneur : activité individuelle, chiffre d'affaires annuel limité à 75 000 DT, formalités simplifiées.",
                        "Entreprise individuelle : patente et immatriculation en votre nom, responsabilité sur vos biens personnels.",
                        "SUARL (un associé) ou SARL (plusieurs associés) : société, capital minimum de 1 000 DT, responsabilité limitée aux apports.",
                        "En cas de doute, faites valider le choix par un comptable ou un avocat.")
                .verify().days(2).after("C_BUDGET").build());
        return list;
    }

    // ------------------------------------------------------------------ 2. creation selon la forme

    private String autoEntrepreneur(List<StepTemplate> steps) {
        steps.add(step("AE_INSCRIPTION", Phase.CREATION, Domain.LEGAL,
                "S'inscrire au registre national de l'auto-entrepreneur")
                .desc("L'inscription se fait en ligne et donne la carte d'auto-entrepreneur.")
                .details("Condition : activité exercée à titre individuel, chiffre d'affaires annuel jusqu'à 75 000 DT.",
                        "Exclusion : les personnes déjà au régime forfaitaire de l'impôt sur le revenu, "
                                + "et celles qui travailleraient surtout pour leur ancien employeur.",
                        "Inscription sur la plateforme en ligne dédiée, avec votre carte d'identité.",
                        "La carte est valable trois ans et renouvelable.")
                .authority("Registre national de l'auto-entrepreneur").days(3).verify().after("C_STATUT").build());
        steps.add(step("AE_SOCIAL", Phase.OBLIGATIONS, Domain.LEGAL, "Activer votre couverture sociale (CNSS)")
                .desc("Le régime prévoit une cotisation sociale sur une base forfaitaire.")
                .details("Vérifiez auprès de la CNSS le montant actuel de la cotisation et sa périodicité.",
                        "Gardez les justificatifs de paiement : ils servent pour vos droits (santé, retraite).")
                .authority("CNSS").catalog("cnss").verify().after("AE_INSCRIPTION").build());
        steps.add(step("AE_DECLARATIONS", Phase.OBLIGATIONS, Domain.FINANCE, "Organiser vos déclarations trimestrielles")
                .desc("Le chiffre d'affaires se déclare chaque trimestre, avec une contribution proportionnelle.")
                .details("Tenez un registre simple des recettes : date, client, montant.",
                        "Déclarez le chiffre d'affaires du trimestre dans les quinze jours qui suivent sa fin.",
                        "La contribution est un petit pourcentage du chiffre d'affaires ; elle remplace plusieurs impôts et taxes.")
                .authority("Registre national de l'auto-entrepreneur").verify().after("AE_INSCRIPTION").build());
        steps.add(step("AE_PLAFOND", Phase.CROISSANCE, Domain.FINANCE, "Surveiller le plafond de 75 000 DT")
                .desc("Au-delà du plafond annuel, l'inscription au registre est radiée.")
                .details("Suivez votre chiffre d'affaires cumulé chaque mois.",
                        "À l'approche du plafond, préparez le passage en entreprise individuelle ou en société.")
                .verify().after("AE_DECLARATIONS").build());
        return "AE_INSCRIPTION";
    }

    private String entrepriseIndividuelle(List<StepTemplate> steps) {
        steps.add(step("EI_EXISTENCE", Phase.CREATION, Domain.LEGAL,
                "Déposer la déclaration d'existence (patente)")
                .desc("Elle donne votre matricule fiscal et votre carte d'identification fiscale.")
                .details("Depuis 2026, la DGI propose le dépôt en ligne avec suivi du dossier (plateforme encore en phase de test).",
                        "Sinon : au bureau de contrôle des impôts dont dépend votre local.",
                        "Dossier complet : matricule fiscal et carte d'identification fiscale délivrés en un jour ouvrable.")
                .authority("Direction générale des impôts (DGI)").url("https://www.finances.gov.tn/fr/e-services")
                .catalog("declaration d existence").days(1).verify().after("C_STATUT").build());
        steps.add(step("EI_RNE", Phase.CREATION, Domain.LEGAL, "Vous immatriculer au RNE (personne physique)")
                .desc("Le registre national des entreprises officialise votre activité.")
                .details("Déclaration d'existence et carte d'identification fiscale (deux copies).",
                        "Copie de la carte d'identité nationale.",
                        "Timbre fiscal de 15 DT et formulaire signé, rempli en arabe.")
                .authority("Registre national des entreprises (RNE)")
                .url("https://idaraty.tn/fr/procedures/premiere-immatriculation-dune-societe-personne-physique-rne")
                .catalog("rne").days(3).verify().after("EI_EXISTENCE").build());
        steps.add(step("EI_CNSS", Phase.OBLIGATIONS, Domain.LEGAL, "Vous affilier à la CNSS")
                .desc("Ouvrir votre compte de cotisant comme travailleur indépendant.")
                .details("Présentez la patente et votre carte d'identité.",
                        "Si vous embauchez, déclarez aussi vos salariés.")
                .authority("CNSS").catalog("cnss").verify().after("EI_EXISTENCE").build());
        steps.add(step("EI_FISCAL", Phase.OBLIGATIONS, Domain.FINANCE, "Choisir votre régime fiscal")
                .desc("Régime forfaitaire ou régime réel : il fixe vos déclarations et votre comptabilité.")
                .details("Comparez les deux régimes avec un comptable, selon votre chiffre d'affaires prévu.",
                        "Notez les échéances de déclaration dans votre agenda dès le premier mois.")
                .authority("Direction générale des impôts (DGI)").verify().after("EI_EXISTENCE").build());
        return "EI_EXISTENCE";
    }

    private String societe(List<StepTemplate> steps, LegalForm form) {
        boolean suarl = form == LegalForm.SUARL;
        String url = suarl
                ? "https://idaraty.tn/fr/procedures/creation-societe-unipersonnelle-a-responsabilite-limitee-suarl-rne"
                : "https://idaraty.tn/fr/procedures/creation-societe-responsabilite-limitee-sarl-rne";
        steps.add(step("SO_DENOMINATION", Phase.CREATION, Domain.LEGAL, "Réserver le nom de la société")
                .desc("Obtenir le certificat négatif : la dénomination n'est pas déjà prise.")
                .details("Préparez deux ou trois noms possibles.", "Le certificat est demandé avant la rédaction finale des statuts.")
                .authority("Registre national des entreprises (RNE)").catalog("certificat negatif").days(2)
                .after("C_STATUT").build());
        steps.add(step("SO_STATUTS", Phase.CREATION, Domain.LEGAL, "Rédiger et signer les statuts")
                .desc(suarl ? "SUARL : un associé unique, qui est souvent aussi le gérant."
                        : "SARL : répartition des parts entre associés et désignation du gérant.")
                .details("Objet social : décrivez précisément votre activité.",
                        "Montant du capital et répartition des parts.",
                        "Nom du gérant et étendue de ses pouvoirs.")
                .days(5).after("SO_DENOMINATION").build());
        steps.add(step("SO_CAPITAL", Phase.CREATION, Domain.FINANCE, "Déposer le capital à la banque")
                .desc("Le capital est bloqué jusqu'à l'immatriculation ; la banque délivre une attestation.")
                .details("Capital minimum : 1 000 DT, libéré à la constitution.",
                        "Comparez les frais et services de deux banques avant d'ouvrir le compte.")
                .authority("Banque tunisienne").verify().days(2).after("SO_STATUTS").build());
        steps.add(step("SO_ENREGISTREMENT", Phase.CREATION, Domain.LEGAL, "Enregistrer les statuts")
                .desc("Les statuts sont enregistrés à la recette des finances.")
                .authority("Recette des finances").verify().days(1).after("SO_CAPITAL").build());
        steps.add(step("SO_EXISTENCE", Phase.CREATION, Domain.LEGAL,
                "Déclaration d'existence (patente) et carte fiscale")
                .desc("La société obtient son matricule fiscal et sa carte d'identification fiscale.")
                .details("Possible en ligne sur la plateforme de la DGI (en phase de test en 2026).")
                .authority("Direction générale des impôts (DGI)").url("https://www.finances.gov.tn/fr/e-services")
                .catalog("declaration d existence").verify().after("SO_ENREGISTREMENT").build());
        steps.add(step("SO_RNE", Phase.CREATION, Domain.LEGAL, "Immatriculer la société au RNE")
                .desc("La société n'a d'existence juridique qu'après l'immatriculation.")
                .details("Les démarches passent en grande partie par le guichet unique de l'APII.",
                        "Délai indicatif : deux à quatre semaines selon le dossier.",
                        "Frais indicatifs hors capital : quelques centaines à plus de mille dinars.")
                .authority("Guichet unique APII · RNE").url(url).catalog("rne").verify().days(15)
                .after("SO_EXISTENCE").build());
        steps.add(step("SO_JORT", Phase.CREATION, Domain.LEGAL, "Publier la constitution au JORT")
                .desc("L'avis de constitution est publié au Journal officiel.")
                .authority("Journal officiel (JORT)").catalog("jort").verify().days(7).after("SO_RNE").build());
        steps.add(step("SO_CNSS", Phase.OBLIGATIONS, Domain.LEGAL, "Affilier la société à la CNSS (employeur)")
                .desc("Obligatoire avant la première embauche, et pour la couverture du gérant.")
                .authority("CNSS").catalog("cnss").verify().after("SO_RNE").build());
        steps.add(step("SO_COMPTA", Phase.OBLIGATIONS, Domain.FINANCE, "Mettre en place la comptabilité")
                .desc("Une société tient une comptabilité et dépose des déclarations fiscales périodiques.")
                .details("Choisissez un expert-comptable dès la création.",
                        "Inscrivez toutes les échéances fiscales et sociales dans un calendrier partagé.")
                .after("SO_EXISTENCE").build());
        return "SO_RNE";
    }

    private void startup(List<StepTemplate> steps) {
        steps.add(step("ST_LABEL", Phase.CREATION, Domain.LEGAL, "Obtenir le label Startup")
                .desc("Le label ouvre les avantages du Startup Act ; la demande se fait en ligne.")
                .details("Société de droit tunisien de moins de huit ans, au modèle innovant et à fort potentiel de croissance.",
                        "Plus des deux tiers du capital détenus par des personnes physiques, des fonds d'investissement ou des startups étrangères.",
                        "Pas encore de société ? Un pré-label laisse six mois pour la créer.",
                        "Réponse en ligne sous trois jours une fois le dossier complet ; une nouvelle demande est possible tous les six mois.")
                .authority("Startup Tunisia").url("https://startup.gov.tn/en/startup_act/how_to_obtain_the_label")
                .catalog("startup").verify().days(30).after("C_STATUT").build());
        steps.add(step("ST_AVANTAGES", Phase.LANCEMENT, Domain.FINANCE, "Demander les avantages du label")
                .desc("Bourse Startup, congé pour création et autres avantages réservés aux startups labellisées.")
                .details("La bourse s'adresse aux fondateurs de nationalité tunisienne installés en Tunisie.",
                        "Le label est valable au plus huit ans à partir de la création de la société.")
                .authority("Startup Tunisia").url("https://idaraty.tn/fr/procedures/obtention-dune-bourse-startup")
                .verify().after("ST_LABEL").build());
    }

    // ------------------------------------------------------------------ 3. etapes du secteur

    /** Ajoute les etapes d'une famille ; renvoie true si la famille a sa propre etape d'autorisation. */
    private boolean sector(List<StepTemplate> steps, SectorFamily family, String anchor, PlanRequest r) {
        switch (family) {
            case RESTAURATION -> {
                steps.add(authorization("RE_AUTORISATION", "Vérifier l'autorisation ou le cahier des charges de la restauration",
                        "Municipalité · ministère du Commerce", anchor,
                        "Renseignez-vous sur le cahier des charges applicable (restaurant, café, traiteur…).",
                        "Vérifiez les règles de la municipalité pour le local et l'enseigne."));
                steps.add(step("RE_HYGIENE", Phase.CREATION, Domain.LEGAL, "Mettre le local aux normes d'hygiène")
                        .details("Circuit propre et sale séparé, points d'eau, stockage au froid.",
                                "Traçabilité des produits et des dates.", "Préparez la visite de contrôle sanitaire.")
                        .authority("Direction régionale de la santé · municipalité").verify().after("RE_AUTORISATION").build());
                steps.add(step("RE_COUT_MATIERE", Phase.CADRAGE, Domain.FINANCE, "Calculer le coût matière et fixer les prix")
                        .details("Fiche technique par plat : ingrédients, quantités, coût.",
                                "Prix de vente à partir du coût matière et des charges fixes.")
                        .after("C_BUDGET").build());
                steps.add(step("RE_VISIBILITE", Phase.LANCEMENT, Domain.MARKETING, "Être visible localement")
                        .details("Fiche Google Maps avec photos, horaires et menu.",
                                "Inscription sur les applications de livraison actives dans votre ville.",
                                "Demandez des avis aux premiers clients.")
                        .after("C_MARCHE").build());
                return true;
            }
            case COMMERCE -> {
                steps.add(step("CO_FOURNISSEURS", Phase.CADRAGE, Domain.FINANCE, "Choisir vos fournisseurs")
                        .details("Comparez au moins trois fournisseurs : prix, délais, conditions de paiement.",
                                "Négociez des délais de paiement pour alléger la trésorerie.")
                        .after("C_BUDGET").build());
                steps.add(step("CO_STOCK", Phase.LANCEMENT, Domain.FINANCE, "Dimensionner le stock de départ")
                        .details("Commencez par les produits qui se vendent le mieux chez les concurrents.",
                                "Prévoyez une rotation de stock et un seuil de réapprovisionnement.")
                        .after("CO_FOURNISSEURS").build());
                String text = (r.sector() == null ? "" : r.sector()) + " " + (r.activity() == null ? "" : r.activity());
                if (SectorFamily.containsWords(text, "en ligne") || SectorFamily.containsWords(text, "e commerce")
                        || SectorFamily.containsWords(text, "ecommerce") || SectorFamily.containsWords(text, "site")) {
                    steps.add(step("CO_VENTE_EN_LIGNE", Phase.CREATION, Domain.LEGAL, "Encadrer la vente en ligne")
                            .details("Conditions générales de vente : prix, livraison, retours.",
                                    "Mentions obligatoires sur le site : identité, matricule fiscal, contact.",
                                    "Données personnelles des clients : renseignez-vous auprès de l'INPDP.")
                            .authority("INPDP (données personnelles)").verify().after(anchor).build());
                }
                steps.add(step("CO_VITRINE", Phase.LANCEMENT, Domain.MARKETING, "Soigner votre vitrine")
                        .details("Vitrine physique ou boutique en ligne : photos nettes, prix affichés.",
                                "Page Facebook ou Instagram avec catalogue à jour.")
                        .after("C_MARCHE").build());
                return false;
            }
            case ARTISANAT -> {
                steps.add(step("AR_CARTE", Phase.CREATION, Domain.LEGAL, "Demander la carte professionnelle d'artisan")
                        .desc("Elle facilite l'accès aux foires, aux programmes d'appui et à certains financements.")
                        .authority("Office national de l'artisanat (ONA)").verify().after(anchor).build());
                steps.add(step("AR_PRIX", Phase.CADRAGE, Domain.FINANCE, "Calculer le prix de revient de chaque pièce")
                        .details("Matière première + temps de travail + part des charges fixes.",
                                "Vérifiez que le prix couvre les remises aux revendeurs.")
                        .after("C_BUDGET").build());
                steps.add(step("AR_SALONS", Phase.LANCEMENT, Domain.MARKETING, "Exposer dans les foires et salons")
                        .details("Repérez les salons d'artisanat de l'année et leurs dates d'inscription.",
                                "Préparez un stock d'exposition et des cartes de visite.")
                        .after("C_MARCHE").build());
                return false;
            }
            case NUMERIQUE -> {
                steps.add(step("NU_CONTRATS", Phase.CREATION, Domain.LEGAL, "Préparer vos contrats et protéger votre travail")
                        .details("Modèle de devis et de contrat : périmètre, délais, paiement, propriété des livrables.",
                                "Conditions générales de vente si vous vendez en ligne.")
                        .after(anchor).build());
                steps.add(step("NU_DEVISES", Phase.LANCEMENT, Domain.FINANCE, "Organiser l'encaissement des clients étrangers")
                        .details("Renseignez-vous auprès de votre banque sur le compte professionnel en devises.",
                                "Respectez les règles de change de la Banque centrale de Tunisie.")
                        .authority("Banque · Banque centrale de Tunisie").verify().after(anchor).build());
                steps.add(step("NU_PORTFOLIO", Phase.LANCEMENT, Domain.MARKETING, "Montrer vos réalisations")
                        .details("Portfolio en ligne avec trois projets détaillés.",
                                "Profil LinkedIn ou plateforme de freelances à jour.")
                        .after("C_MARCHE").build());
                return false;
            }
            case AGRICULTURE -> {
                steps.add(authorization("AG_APIA", "Déclarer le projet auprès de l'APIA",
                        "Agence de promotion des investissements agricoles (APIA)", anchor,
                        "L'APIA accompagne les investissements agricoles et la pêche.",
                        "Renseignez-vous aussi auprès du commissariat régional au développement agricole (CRDA)."));
                steps.add(step("AG_SAISONS", Phase.CADRAGE, Domain.FINANCE, "Planifier la trésorerie selon les saisons")
                        .details("Dépenses avant récolte, recettes après : prévoyez le décalage.",
                                "Étudiez les crédits de campagne proposés par les banques.")
                        .after("C_BUDGET").build());
                return true;
            }
            case TOURISME -> {
                steps.add(authorization("TO_AUTORISATION", "Vérifier l'autorisation touristique",
                        "Ministère du Tourisme · ONTT", anchor,
                        "L'hébergement et les agences de voyage relèvent d'une réglementation propre.",
                        "Renseignez-vous sur le classement et les normes du type d'hébergement visé."));
                steps.add(step("TO_RESERVATION", Phase.LANCEMENT, Domain.MARKETING, "Être présent sur les plateformes de réservation")
                        .details("Photos professionnelles et description en plusieurs langues.",
                                "Calendrier et prix à jour, réponses rapides aux messages.")
                        .after("C_MARCHE").build());
                steps.add(step("TO_SAISON", Phase.CADRAGE, Domain.FINANCE, "Anticiper la saisonnalité")
                        .details("Prévoyez la trésorerie de la basse saison.", "Proposez des offres hors saison.")
                        .after("C_BUDGET").build());
                return true;
            }
            case SANTE_BEAUTE -> {
                steps.add(authorization("SB_AUTORISATION", "Vérifier l'autorisation professionnelle",
                        "Ordre professionnel · ministère de la Santé", anchor,
                        "Les professions de santé exigent l'inscription à l'ordre et des autorisations propres.",
                        "Les activités de beauté et de bien-être ont aussi des règles d'hygiène et d'équipement."));
                steps.add(step("SB_RENDEZ_VOUS", Phase.LANCEMENT, Domain.MARKETING, "Mettre en place la prise de rendez-vous")
                        .details("Agenda en ligne ou numéro dédié.", "Rappels aux clients la veille du rendez-vous.")
                        .after("C_MARCHE").build());
                return true;
            }
            case TRANSPORT -> {
                steps.add(authorization("TR_AUTORISATION", "Vérifier l'autorisation de transport",
                        "Ministère du Transport", anchor,
                        "Le transport de personnes et certaines activités de transport de marchandises sont réglementés.",
                        "Vérifiez les permis et documents exigés pour vos véhicules."));
                steps.add(step("TR_ASSURANCE", Phase.CREATION, Domain.FINANCE, "Assurer les véhicules et les marchandises")
                        .details("Comparez au moins deux assureurs.", "Vérifiez la couverture des marchandises transportées.")
                        .after("C_BUDGET").build());
                return true;
            }
            case FORMATION -> {
                steps.add(authorization("FO_AGREMENT", "Vérifier l'agrément de formation ou d'enseignement",
                        "Ministère de l'Éducation · ministère de l'Emploi et de la Formation professionnelle", anchor,
                        "Les établissements d'enseignement et de formation sont soumis à agrément ou à cahier des charges.",
                        "Le soutien scolaire et le coaching peuvent relever de règles différentes : renseignez-vous."));
                steps.add(step("FO_CATALOGUE", Phase.LANCEMENT, Domain.MARKETING, "Construire votre catalogue de formations")
                        .details("Programme, durée, prix et public de chaque formation.",
                                "Une séance d'essai ou un atelier gratuit pour vous faire connaître.")
                        .after("C_MARCHE").build());
                return true;
            }
            case BATIMENT_SERVICES -> {
                steps.add(step("BS_ASSURANCE", Phase.CREATION, Domain.FINANCE, "Souscrire une assurance responsabilité civile professionnelle")
                        .details("Indispensable pour intervenir chez des clients.", "Gardez l'attestation à portée de main.")
                        .after(anchor).build());
                steps.add(step("BS_DEVIS", Phase.LANCEMENT, Domain.FINANCE, "Standardiser vos devis et acomptes")
                        .details("Modèle de devis clair, avec acompte à la commande.", "Délais et conditions écrits.")
                        .after("C_BUDGET").build());
                steps.add(step("BS_AVIS", Phase.LANCEMENT, Domain.MARKETING, "Développer le bouche-à-oreille")
                        .details("Photos avant et après de vos chantiers.", "Demandez un avis à chaque client satisfait.")
                        .after("C_MARCHE").build());
                return false;
            }
            case IMPORT_EXPORT -> {
                steps.add(authorization("IE_REGIME", "Vérifier le régime de vos produits à l'import ou à l'export",
                        "Ministère du Commerce · douane", anchor,
                        "Les produits hors de la liste de libre importation demandent une autorisation du ministère du Commerce.",
                        "Ces demandes passent par un intermédiaire agréé (votre banque)."));
                steps.add(step("IE_DOUANE", Phase.CREATION, Domain.LEGAL, "Préparer les formalités douanières")
                        .details("Codes douaniers de vos produits.", "Choix d'un transitaire.")
                        .authority("Douane tunisienne").verify().after("IE_REGIME").build());
                steps.add(step("IE_PAIEMENTS", Phase.LANCEMENT, Domain.FINANCE, "Organiser les paiements internationaux")
                        .details("Domiciliation des opérations auprès de votre banque.",
                                "Délais de paiement et risque de change.")
                        .authority("Banque (intermédiaire agréé)").verify().after("IE_REGIME").build());
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private static StepTemplate authorization(String code, String title, String authority, String anchor,
                                              String... details) {
        return step(code, Phase.CREATION, Domain.LEGAL, title)
                .desc("Votre secteur est réglementé : vérifiez les exigences avant d'ouvrir.")
                .details(details).authority(authority).verify().after(anchor).build();
    }

    // ------------------------------------------------------------------ 4. lancement et croissance

    private void lancement(List<StepTemplate> steps, String anchor, PlanRequest r, List<SectorFamily> families) {
        steps.add(step("L_BANQUE", Phase.LANCEMENT, Domain.FINANCE, "Ouvrir un compte bancaire professionnel")
                .desc("Séparer l'argent de l'activité de vos dépenses personnelles.")
                .details("Comparez les frais de tenue de compte et de paiement par carte.",
                        "Demandez un terminal de paiement si vos clients paient sur place.")
                .after(anchor).build());
        steps.add(step(FIRST_INVOICE, Phase.LANCEMENT, Domain.FINANCE, "Émettre votre première facture")
                .desc("Cette étape se termine toute seule quand une facture est envoyée dans l'onglet Finance.")
                .details("Mentions : identité, matricule fiscal, date, numéro, détail et total.",
                        "Numérotez vos factures dans l'ordre, sans trou.")
                .after("L_BANQUE").build());
        steps.add(step("L_PRESENCE", Phase.LANCEMENT, Domain.MARKETING, "Créer votre présence en ligne")
                .details("Fiche Google Maps (adresse, horaires, téléphone).",
                        "Une page sur le réseau social de votre clientèle.",
                        "Les mêmes coordonnées partout.")
                .after("C_MARCHE").build());
        steps.add(step(FIRST_CAMPAIGN, Phase.LANCEMENT, Domain.MARKETING, "Lancer votre première campagne")
                .desc("Cette étape se termine toute seule quand une campagne passe à l'état actif dans l'onglet Marketing.")
                .details("Un objectif mesurable (ex. 50 premiers clients).", "Un budget et une durée fixés à l'avance.")
                .after("L_PRESENCE").build());
        steps.add(step("G_TRESORERIE", Phase.CROISSANCE, Domain.FINANCE, "Suivre la trésorerie chaque mois")
                .details("Comparez recettes et dépenses au budget de départ.",
                        "Anticipez les échéances fiscales et sociales.")
                .after(FIRST_INVOICE).build());
        steps.add(step("G_FIDELISATION", Phase.CROISSANCE, Domain.MARKETING, "Fidéliser vos premiers clients")
                .details("Demandez un avis après chaque vente.", "Proposez une offre de parrainage ou de fidélité.")
                .after(FIRST_CAMPAIGN).build());
    }

    // ------------------------------------------------------------------ catalogue de legal-service

    private List<StepTemplate> linkCatalogue(List<StepTemplate> steps, List<ProcedureDto> catalogue, String anchor,
                                             LegalForm form) {
        List<StepTemplate> result = new ArrayList<>(steps);
        Set<String> linked = new HashSet<>();
        for (ProcedureDto procedure : catalogue) {
            if (procedure == null || procedure.id() == null || procedure.title() == null) {
                continue;
            }
            List<String> documents = procedure.documents() == null ? List.of() : procedure.documents().stream()
                    .map(d -> "Pièce à fournir : " + d.name() + (d.mandatory() ? "" : " (si disponible)")).toList();
            int match = -1;
            for (int i = 0; i < result.size(); i++) {
                StepTemplate s = result.get(i);
                if (s.catalogKey() != null && s.refId() == null && !linked.contains(s.code())
                        && SectorFamily.containsWords(procedure.title(), s.catalogKey())) {
                    match = i;
                    break;
                }
            }
            if (match >= 0) {
                StepTemplate s = result.get(match);
                result.set(match, s.linkedTo(procedure.id(), documents, procedure.estimatedDays()));
                linked.add(s.code());
            } else {
                List<String> details = new ArrayList<>(documents);
                if (form == LegalForm.AUTO_ENTREPRENEUR) {
                    details.add("Selon votre situation d'auto-entrepreneur, cette démarche peut ne pas s'appliquer : à confirmer.");
                }
                result.add(new StepTemplate("LEGAL_PROC_" + procedure.id(), Phase.CREATION, Domain.LEGAL,
                        procedure.title(), procedure.description(), List.copyOf(details), procedure.authority(),
                        procedure.estimatedDays(), null, List.of(anchor), true, null, procedure.id()));
            }
        }
        return result;
    }

    // ------------------------------------------------------------------ ordre et coherence

    /** Tri par phase, puis ordre d'ajout ; les prerequis inconnus (autre parcours) sont retires. */
    private static List<StepTemplate> order(List<StepTemplate> steps) {
        Map<String, StepTemplate> byCode = new LinkedHashMap<>();
        for (StepTemplate s : steps) {
            byCode.putIfAbsent(s.code(), s);
        }
        List<StepTemplate> unique = new ArrayList<>(byCode.values());
        List<StepTemplate> sorted = new ArrayList<>();
        for (int i = 0; i < unique.size(); i++) {
            sorted.add(unique.get(i));
        }
        sorted.sort(Comparator.comparing((StepTemplate s) -> s.phase().ordinal()).thenComparing(unique::indexOf));
        return sorted.stream()
                .map(s -> s.withPrerequisites(s.prerequisites().stream()
                        .filter(p -> byCode.containsKey(p) && !p.equals(s.code())).toList()))
                .toList();
    }

    static String label(LegalForm form) {
        return switch (form) {
            case AUTO_ENTREPRENEUR -> "auto-entrepreneur";
            case ENTREPRISE_INDIVIDUELLE -> "entreprise individuelle";
            case SUARL -> "SUARL";
            case SARL -> "SARL";
        };
    }
}
