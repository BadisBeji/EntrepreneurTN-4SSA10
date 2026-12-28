package com.entrepreneurtn.funding.service;

import com.entrepreneurtn.funding.domain.*;
import com.entrepreneurtn.funding.domain.Types.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.util.Set;

@Component
public class CatalogInitializer implements CommandLineRunner {
    private final ProgramRepository programs;
    public CatalogInitializer(ProgramRepository programs) { this.programs = programs; }

    @Override @Transactional
    public void run(String... args) {
        if (programs.count() != 0) return;
        var all = Set.of(ProjectType.INDIVIDUEL, ProjectType.SOCIETE, ProjectType.STARTUP);
        var companies = Set.of(ProjectType.SOCIETE, ProjectType.STARTUP);
        var startups = Set.of(ProjectType.STARTUP);
        add("Crédit professionnel", "BTS Bank", Kind.LOAN, all,
                "Financement de la création ou du développement d’une activité professionnelle.",
                "https://www.bts.com.tn/solutions/produit/credit-professionnel-Mg");
        add("Prêt création", "BFPME", Kind.LOAN, companies,
                "Cofinancement de projets de création de biens et services, sous conditions.",
                "https://www.bfpme.com.tn/fr/produits/creation");
        add("Microcrédit création", "Enda Tamweel", Kind.MICROCREDIT, Set.of(ProjectType.INDIVIDUEL),
                "Microfinance destinée aux microentrepreneurs et aux créateurs d’activité.",
                "https://www.endatamweel.tn/");
        add("AIR", "Startup Tunisia", Kind.GRANT, startups,
                "Subvention pour développer une preuve de concept innovante à un stade précoce.",
                "https://startup.gov.tn/fr/startup_ecosystem/flywheel/air");
        add("AIR²", "Startup Tunisia", Kind.GRANT, startups,
                "Soutien à la préparation d’une levée de fonds pour les startups en phase seed.",
                "https://startup.gov.tn/startup_ecosystem/flywheel/air2");
        add("Fonds sous-jacents ANAVA", "Smart Capital", Kind.EQUITY, startups,
                "ANAVA investit dans des fonds de capital-risque. Contacter les fonds sous-jacents pour les modalités.",
                "https://smartcapital.tn/?page_id=326");
    }
    private void add(String name, String organization, Kind kind, Set<ProjectType> types,
                     String description, String url) {
        var p = new FundingProgram();
        p.name = name; p.organization = organization; p.kind = kind;
        p.setTypes(types); p.description = description; p.infoUrl = url;
        p.toVerify = true; p.active = true;
        programs.save(p);
    }
}
