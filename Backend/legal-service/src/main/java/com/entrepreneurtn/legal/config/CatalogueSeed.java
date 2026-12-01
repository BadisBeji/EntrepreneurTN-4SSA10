package com.entrepreneurtn.legal.config;

import com.entrepreneurtn.legal.domain.Procedure;
import com.entrepreneurtn.legal.domain.ProcedureDocument;
import com.entrepreneurtn.legal.domain.ProcedureRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Catalogue de démarches inséré au premier démarrage (table vide). Les démarches SOCIETE servent
 * directement à roadmap-service quand il crée un projet de ce type. Idempotent : rien n'est inséré
 * si le catalogue contient déjà des lignes.
 */
@Configuration
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class CatalogueSeed {

    private static final Logger log = LoggerFactory.getLogger(CatalogueSeed.class);

    @Bean
    public CommandLineRunner seedCatalogue(ProcedureRepository procedures) {
        return args -> {
            if (procedures.count() > 0) {
                log.info("Catalogue déjà initialisé : {} démarche(s)", procedures.count());
                return;
            }
            save(procedures, procedure("Obtention du certificat négatif de dénomination sociale",
                    "Réserver la dénomination de la société auprès du registre national des entreprises.",
                    "RNE", "SOCIETE", 2,
                    doc("Formulaire de demande signé", true),
                    doc("Reçu de paiement des frais", true)));
            save(procedures, procedure("Dépôt des statuts et immatriculation au RNE",
                    "Déposer les statuts notariés et obtenir l'identifiant unique du registre national des entreprises.",
                    "RNE", "SOCIETE", 5,
                    doc("Statuts notariés", true),
                    doc("Procès-verbal de constitution", true),
                    doc("Attestation de dépôt du capital", true),
                    doc("Certificat négatif", true)));
            save(procedures, procedure("Publication légale au Journal Officiel (JORT)",
                    "Publier l'avis de constitution de la société au Journal Officiel de la République Tunisienne.",
                    "JORT", "SOCIETE", 7,
                    doc("Extrait de l'immatriculation au RNE", true)));
            save(procedures, procedure("Déclaration d'existence fiscale (patente)",
                    "Déclarer le début d'activité auprès de la recette des finances compétente.",
                    "DGI", "SOCIETE", 10,
                    doc("Carte d'identité fiscale", true),
                    doc("Statuts de la société", true),
                    doc("Attestation d'immatriculation au RNE", true),
                    doc("Contrat de location du local", false)));

            save(procedures, procedure("Déclaration d'existence en personne physique",
                    "Déclarer le début d'activité d'un entrepreneur individuel auprès de la recette des finances.",
                    "DGI", "INDIVIDUEL", 5,
                    doc("Carte d'identité nationale", true),
                    doc("Justificatif de domicile", true),
                    doc("Contrat de location du local", false)));
            save(procedures, procedure("Affiliation à la CNSS",
                    "Immatriculer l'entrepreneur individuel et ouvrir son compte cotisant à la sécurité sociale.",
                    "CNSS", "INDIVIDUEL", 7,
                    doc("Patente", true),
                    doc("Carte d'identité nationale", true)));

            save(procedures, procedure("Obtention du label Startup Act",
                    "Déposer le dossier de labellisation pour bénéficier des avantages du Startup Act.",
                    "Startup Act", "STARTUP", 30,
                    doc("Statuts de la société", true),
                    doc("Business plan ou pitch deck", true),
                    doc("Liste des associés et répartition du capital", true)));
            save(procedures, procedure("Immatriculation au RNE d'une startup",
                    "Immatriculer la startup au registre national des entreprises avant la demande de label.",
                    "RNE", "STARTUP", 5,
                    doc("Statuts notariés", true),
                    doc("Procès-verbal de constitution", true)));

            log.info("Catalogue initialisé : {} démarche(s)", procedures.count());
        };
    }

    private static Procedure procedure(String title, String description, String authority, String projectType,
                                       Integer estimatedDays, ProcedureDocument... documents) {
        Procedure procedure = new Procedure(title, description, authority, projectType, estimatedDays);
        for (ProcedureDocument document : documents) {
            procedure.addDocument(document);
        }
        return procedure;
    }

    private static ProcedureDocument doc(String name, boolean mandatory) {
        return new ProcedureDocument(name, mandatory);
    }

    private static void save(ProcedureRepository procedures, Procedure procedure) {
        procedures.save(procedure);
    }
}
