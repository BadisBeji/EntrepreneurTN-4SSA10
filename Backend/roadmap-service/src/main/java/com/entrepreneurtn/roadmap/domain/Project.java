package com.entrepreneurtn.roadmap.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Set;

@Entity
@Table(name = "projects")
public class Project {

    /** Type de projet : sert aussi a filtrer le catalogue de legal-service (contrat partage). */
    public enum Type { INDIVIDUEL, SOCIETE, STARTUP }

    /**
     * Forme juridique en Tunisie. Elle choisit le parcours de creation de la feuille de route.
     * AUTO_ENTREPRENEUR et ENTREPRISE_INDIVIDUELLE : activite individuelle. SUARL et SARL : societe ou startup.
     */
    public enum LegalForm {
        AUTO_ENTREPRENEUR, ENTREPRISE_INDIVIDUELLE, SUARL, SARL;

        public boolean allowedFor(Type type) {
            return type == Type.INDIVIDUEL
                    ? Set.of(AUTO_ENTREPRENEUR, ENTREPRISE_INDIVIDUELLE).contains(this)
                    : Set.of(SUARL, SARL).contains(this);
        }

        /** Forme retenue quand l'utilisateur n'en choisit pas. */
        public static LegalForm defaultFor(Type type) {
            return type == Type.INDIVIDUEL ? ENTREPRISE_INDIVIDUELLE : SARL;
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Identifiant Keycloak de l'utilisateur (claim sub, un UUID). */
    @Column(nullable = false, length = 36)
    private String ownerId;

    @Column(nullable = false)
    private String name;

    /** Secteur en texte libre (ex. « Restauration », « Développement web »). */
    @Column(nullable = false)
    private String sector;

    /** Description libre de l'activité : sert, avec le secteur, a adapter la feuille de route. */
    @Column(length = 1000)
    private String activity;

    private String region;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Type projectType;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private LegalForm legalForm;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Project() {
    }

    public Project(String ownerId, String name, String sector, String activity, String region, Type projectType,
                   LegalForm legalForm) {
        this.ownerId = ownerId;
        update(name, sector, activity, region, projectType, legalForm);
    }

    public void update(String name, String sector, String activity, String region, Type projectType,
                       LegalForm legalForm) {
        this.name = name;
        this.sector = sector;
        this.activity = activity;
        this.region = region;
        this.projectType = projectType;
        this.legalForm = legalForm;
    }

    /** Forme effective : celle choisie, sinon celle par defaut du type (projets crees avant ce champ). */
    public LegalForm effectiveLegalForm() {
        return legalForm != null ? legalForm : LegalForm.defaultFor(projectType);
    }

    public Long getId() { return id; }
    public String getOwnerId() { return ownerId; }
    public String getName() { return name; }
    public String getSector() { return sector; }
    public String getActivity() { return activity; }
    public String getRegion() { return region; }
    public Type getProjectType() { return projectType; }
    public LegalForm getLegalForm() { return legalForm; }
    public Instant getCreatedAt() { return createdAt; }
}
