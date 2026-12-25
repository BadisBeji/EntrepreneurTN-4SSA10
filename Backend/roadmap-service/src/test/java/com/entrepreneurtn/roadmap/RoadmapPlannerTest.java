package com.entrepreneurtn.roadmap;

import com.entrepreneurtn.roadmap.client.LegalClient.DocumentDto;
import com.entrepreneurtn.roadmap.client.LegalClient.ProcedureDto;
import com.entrepreneurtn.roadmap.domain.Project.LegalForm;
import com.entrepreneurtn.roadmap.domain.Project.Type;
import com.entrepreneurtn.roadmap.domain.Step;
import com.entrepreneurtn.roadmap.service.plan.RoadmapPlanner;
import com.entrepreneurtn.roadmap.service.plan.RoadmapPlanner.PlanRequest;
import com.entrepreneurtn.roadmap.service.plan.SectorFamily;
import com.entrepreneurtn.roadmap.service.plan.StepTemplate;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Le planificateur seul, sans Spring : parcours tunisiens, secteurs reconnus, catalogue de legal-service. */
class RoadmapPlannerTest {

    private final RoadmapPlanner planner = new RoadmapPlanner();

    private List<StepTemplate> plan(Type type, LegalForm form, String sector, String activity) {
        return planner.plan(new PlanRequest(type, form, "Projet", sector, activity, "Sousse"), List.of());
    }

    private static List<String> codes(List<StepTemplate> steps) {
        return steps.stream().map(StepTemplate::code).toList();
    }

    @Test
    void autoEntrepreneurFollowsTheRegistryPathNotTheCompanyOne() {
        List<String> codes = codes(plan(Type.INDIVIDUEL, LegalForm.AUTO_ENTREPRENEUR, "Graphisme", null));
        assertThat(codes).contains("AE_INSCRIPTION", "AE_DECLARATIONS", "AE_PLAFOND", "C_STATUT", "L_FACTURE");
        assertThat(codes).noneMatch(c -> c.startsWith("SO_") || c.startsWith("EI_") || c.startsWith("ST_"));
    }

    @Test
    void entrepriseIndividuelleUsesThePatenteAndTheRne() {
        List<String> codes = codes(plan(Type.INDIVIDUEL, LegalForm.ENTREPRISE_INDIVIDUELLE, "Épicerie", null));
        assertThat(codes).contains("EI_EXISTENCE", "EI_RNE", "EI_CNSS", "EI_FISCAL");
        assertThat(codes).noneMatch(c -> c.startsWith("AE_") || c.startsWith("SO_"));
    }

    @Test
    void aStartupGetsTheCompanyPathAndTheLabel() {
        List<String> codes = codes(plan(Type.STARTUP, LegalForm.SUARL, "Application mobile", "SaaS de réservation"));
        assertThat(codes).contains("SO_DENOMINATION", "SO_CAPITAL", "SO_RNE", "SO_JORT", "ST_LABEL", "ST_AVANTAGES");
    }

    @Test
    void withoutLegalFormTheDefaultOfTheTypeIsUsed() {
        assertThat(codes(plan(Type.SOCIETE, null, "Conseil", null))).contains("SO_RNE");
        assertThat(codes(plan(Type.INDIVIDUEL, null, "Conseil", null))).contains("EI_EXISTENCE");
    }

    @Test
    void theFreeTextSectorAndActivityAddSectorSteps() {
        List<String> cafe = codes(plan(Type.SOCIETE, LegalForm.SARL, "Pâtisserie", "Café et salon de thé"));
        assertThat(cafe).contains("RE_AUTORISATION", "RE_HYGIENE", "RE_COUT_MATIERE", "RE_VISIBILITE");
        assertThat(cafe).doesNotContain("GE_AUTORISATION");   // le secteur a sa propre etape d'autorisation

        List<String> shop = codes(plan(Type.INDIVIDUEL, null, "Commerce", "Boutique en ligne de cosmétiques"));
        assertThat(shop).contains("CO_FOURNISSEURS", "CO_VENTE_EN_LIGNE", "GE_AUTORISATION");

        List<String> physicalShop = codes(plan(Type.INDIVIDUEL, null, "Commerce de détail", "Magasin de vêtements"));
        assertThat(physicalShop).contains("CO_FOURNISSEURS").doesNotContain("CO_VENTE_EN_LIGNE");
    }

    @Test
    void sectorDetectionIgnoresAccentsAndDoesNotConfuseSimilarWords() {
        assertThat(SectorFamily.detect("PÂTISSERIES traditionnelles")).containsExactly(SectorFamily.RESTAURATION);
        assertThat(SectorFamily.detect("Coursier à vélo")).containsExactly(SectorFamily.TRANSPORT);
        assertThat(SectorFamily.detect("Plateforme de mise en relation")).doesNotContain(SectorFamily.RESTAURATION);
        assertThat(SectorFamily.detect("Maison d'hôtes à Djerba")).containsExactly(SectorFamily.TOURISME);
        assertThat(SectorFamily.detect("Agence immobilière")).isEmpty();
    }

    @Test
    void aMinorMentionDescribesTheClientsNotTheActivity() {
        // cas reel trouve pendant le test de bout en bout : la clientele touristique ne fait pas un hotel
        assertThat(SectorFamily.detect("Restauration", "Café et pâtisseries pour les touristes"))
                .containsExactly(SectorFamily.RESTAURATION);
        // deux activites aussi presentes l'une que l'autre restent toutes les deux
        assertThat(SectorFamily.detect("Import export", "Café et torréfaction"))
                .containsExactlyInAnyOrder(SectorFamily.IMPORT_EXPORT, SectorFamily.RESTAURATION);
    }

    @Test
    void anUnknownSectorStillGetsTheGenericAuthorizationCheck() {
        assertThat(codes(plan(Type.INDIVIDUEL, null, "Agence immobilière", null))).contains("GE_AUTORISATION");
    }

    @Test
    void catalogueProceduresAreLinkedToEquivalentStepsInsteadOfDuplicated() {
        List<ProcedureDto> catalogue = List.of(
                new ProcedureDto(11L, "Dépôt des statuts et immatriculation au RNE", "", "RNE", 5,
                        List.of(new DocumentDto("Statuts notariés", true), new DocumentDto("Bail", false))),
                new ProcedureDto(12L, "Publication légale au Journal Officiel (JORT)", "", "JORT", 7, List.of()),
                new ProcedureDto(13L, "Démarche spéciale de test", "Description", "Autorité", 4, List.of()));
        List<StepTemplate> steps = planner.plan(new PlanRequest(Type.SOCIETE, LegalForm.SARL, "P", "Conseil", null, null),
                catalogue);

        StepTemplate rne = steps.stream().filter(s -> s.code().equals("SO_RNE")).findFirst().orElseThrow();
        assertThat(rne.refId()).isEqualTo(11L);
        assertThat(rne.details()).contains("Pièce à fournir : Statuts notariés", "Pièce à fournir : Bail (si disponible)");
        assertThat(steps.stream().filter(s -> s.code().equals("SO_JORT")).findFirst().orElseThrow().refId()).isEqualTo(12L);

        StepTemplate extra = steps.stream().filter(s -> s.code().equals("LEGAL_PROC_13")).findFirst().orElseThrow();
        assertThat(extra.refId()).isEqualTo(13L);
        assertThat(extra.domain()).isEqualTo(Step.Domain.LEGAL);
        assertThat(steps.stream().filter(s -> 11L == (s.refId() == null ? 0 : s.refId())).count()).isEqualTo(1);
    }

    @Test
    void thePlanIsCoherentCodesUniquePhasesOrderedPrerequisitesExist() {
        for (Type type : Type.values()) {
            for (LegalForm form : LegalForm.values()) {
                if (!form.allowedFor(type)) continue;
                List<StepTemplate> steps = plan(type, form, "Restauration import export", "Traiteur et vente en ligne");
                Set<String> codes = new HashSet<>(codes(steps));
                assertThat(codes).hasSameSizeAs(steps);
                for (int i = 1; i < steps.size(); i++) {
                    assertThat(steps.get(i).phase().ordinal()).isGreaterThanOrEqualTo(steps.get(i - 1).phase().ordinal());
                }
                steps.forEach(s -> assertThat(codes).containsAll(s.prerequisites()));
                assertThat(steps).allMatch(s -> !s.title().isBlank());
                assertThat(steps.size()).isGreaterThan(15);   // une feuille de route reellement remplie
            }
        }
    }
}
