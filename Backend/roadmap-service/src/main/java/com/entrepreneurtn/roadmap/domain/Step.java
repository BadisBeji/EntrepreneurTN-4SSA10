package com.entrepreneurtn.roadmap.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.Arrays;
import java.util.List;

/**
 * Une etape de la feuille de route.
 * code : cle stable de l'etape dans le plan (ex. SO_RNE) ; permet de regenerer le plan sans perdre les statuts.
 * refId : id de l'objet lie dans un autre service (ex. id de la demarche legale), utilise par les evenements.
 */
@Entity
@Table(name = "steps")
public class Step {

    public enum Domain { LEGAL, FINANCE, MARKETING }

    public enum Status { TODO, IN_PROGRESS, DONE }

    /** Grandes phases, dans l'ordre : elles forment les colonnes de la vue en noeuds. */
    public enum Phase { CADRAGE, CREATION, OBLIGATIONS, LANCEMENT, CROISSANCE }

    private static final String SEPARATOR = "\n";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id")
    private Project project;

    @Column(length = 80)
    private String code;

    @Column(nullable = false)
    private String title;

    @Column(length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Domain domain;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Phase phase;

    @Column(nullable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.TODO;

    private Long refId;

    /** Points concrets a realiser, un par ligne. */
    @Column(length = 4000)
    private String details;

    @Column(length = 150)
    private String authority;

    private Integer estimatedDays;

    @Column(length = 300)
    private String infoUrl;

    /** Codes des etapes a terminer avant celle-ci, separes par des virgules. */
    @Column(length = 500)
    private String prerequisites;

    /** true si l'information est indicative et doit etre confirmee aupres de l'administration. */
    private Boolean toVerify;

    protected Step() {
    }

    public Step(Project project, String title, String description, Domain domain, int position, Long refId) {
        this.project = project;
        this.title = title;
        this.description = description;
        this.domain = domain;
        this.position = position;
        this.refId = refId;
    }

    /** Copie le contenu d'une etape du plan (tout sauf le statut, qui appartient a l'utilisateur). */
    public void applyPlan(String code, Phase phase, String title, String description, Domain domain, int position,
                          Long refId, List<String> details, String authority, Integer estimatedDays, String infoUrl,
                          List<String> prerequisites, boolean toVerify) {
        this.code = code;
        this.phase = phase;
        this.title = title;
        this.description = description;
        this.domain = domain;
        this.position = position;
        this.refId = refId;
        this.details = details == null || details.isEmpty() ? null : String.join(SEPARATOR, details);
        this.authority = authority;
        this.estimatedDays = estimatedDays;
        this.infoUrl = infoUrl;
        this.prerequisites = prerequisites == null || prerequisites.isEmpty() ? null : String.join(",", prerequisites);
        this.toVerify = toVerify;
    }

    public Long getId() { return id; }
    public Project getProject() { return project; }
    public String getCode() { return code; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Domain getDomain() { return domain; }
    public Phase getPhase() { return phase; }
    public int getPosition() { return position; }
    public Status getStatus() { return status; }
    public Long getRefId() { return refId; }
    public String getAuthority() { return authority; }
    public Integer getEstimatedDays() { return estimatedDays; }
    public String getInfoUrl() { return infoUrl; }
    public boolean isToVerify() { return Boolean.TRUE.equals(toVerify); }

    public List<String> getDetails() {
        return details == null || details.isBlank() ? List.of() : Arrays.asList(details.split(SEPARATOR));
    }

    public List<String> getPrerequisites() {
        return prerequisites == null || prerequisites.isBlank() ? List.of() : Arrays.asList(prerequisites.split(","));
    }

    public void setStatus(Status status) { this.status = status; }
}
