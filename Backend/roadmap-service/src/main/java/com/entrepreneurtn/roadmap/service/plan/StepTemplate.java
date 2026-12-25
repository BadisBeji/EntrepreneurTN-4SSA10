package com.entrepreneurtn.roadmap.service.plan;

import com.entrepreneurtn.roadmap.domain.Step;

import java.util.ArrayList;
import java.util.List;

/**
 * Une etape proposee par le plan, avant enregistrement.
 * catalogKey : mots a chercher dans le titre d'une demarche du catalogue de legal-service ; si trouves, l'etape
 * prend l'id de la demarche (refId), ce qui permet a l'evenement ProcedureCompleted de la terminer.
 */
public record StepTemplate(String code, Step.Phase phase, Step.Domain domain, String title, String description,
                           List<String> details, String authority, Integer estimatedDays, String infoUrl,
                           List<String> prerequisites, boolean toVerify, String catalogKey, Long refId) {

    StepTemplate linkedTo(Long procedureId, List<String> extraDetails, Integer catalogueDays) {
        List<String> merged = new ArrayList<>(details);
        merged.addAll(extraDetails);
        return new StepTemplate(code, phase, domain, title, description, List.copyOf(merged), authority,
                estimatedDays != null ? estimatedDays : catalogueDays, infoUrl, prerequisites, toVerify,
                catalogKey, procedureId);
    }

    StepTemplate withPrerequisites(List<String> kept) {
        return new StepTemplate(code, phase, domain, title, description, details, authority, estimatedDays, infoUrl,
                List.copyOf(kept), toVerify, catalogKey, refId);
    }

    /** Constructeur fluide, pour garder le plan lisible. */
    static Builder step(String code, Step.Phase phase, Step.Domain domain, String title) {
        return new Builder(code, phase, domain, title);
    }

    static final class Builder {
        private final String code;
        private final Step.Phase phase;
        private final Step.Domain domain;
        private final String title;
        private String description = "";
        private final List<String> details = new ArrayList<>();
        private String authority;
        private Integer days;
        private String url;
        private final List<String> after = new ArrayList<>();
        private boolean verify;
        private String catalogKey;

        private Builder(String code, Step.Phase phase, Step.Domain domain, String title) {
            this.code = code;
            this.phase = phase;
            this.domain = domain;
            this.title = title;
        }

        Builder desc(String value) { this.description = value; return this; }
        Builder details(String... lines) { this.details.addAll(List.of(lines)); return this; }
        Builder detail(String line) { if (line != null && !line.isBlank()) this.details.add(line); return this; }
        Builder authority(String value) { this.authority = value; return this; }
        Builder days(int value) { this.days = value; return this; }
        Builder url(String value) { this.url = value; return this; }
        Builder after(String... codes) { this.after.addAll(List.of(codes)); return this; }
        /** Information indicative (montant, delai, regle) : a confirmer aupres de l'administration. */
        Builder verify() { this.verify = true; return this; }
        Builder catalog(String key) { this.catalogKey = key; return this; }

        StepTemplate build() {
            return new StepTemplate(code, phase, domain, title, description, List.copyOf(details), authority, days,
                    url, List.copyOf(after), verify, catalogKey, null);
        }
    }
}
