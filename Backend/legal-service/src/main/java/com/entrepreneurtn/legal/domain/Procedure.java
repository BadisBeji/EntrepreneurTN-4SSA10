package com.entrepreneurtn.legal.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.util.ArrayList;
import java.util.List;

/** Démarche légale ou administrative du catalogue (ex. immatriculation au RNE). */
@Entity
@Table(name = "procedures",
        uniqueConstraints = @UniqueConstraint(name = "uk_procedure_title_type", columnNames = {"title", "project_type"}))
public class Procedure {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(length = 2000)
    private String description;

    /** Autorité compétente (RNE, DGI, CNSS, ...). */
    @Column(nullable = false, length = 150)
    private String authority;

    /** INDIVIDUEL, SOCIETE ou STARTUP (mêmes valeurs que le type de projet de roadmap-service). */
    @Column(name = "project_type", nullable = false, length = 20)
    private String projectType;

    /** Délai indicatif en jours. */
    private Integer estimatedDays;

    @OneToMany(mappedBy = "procedure", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<ProcedureDocument> documents = new ArrayList<>();

    protected Procedure() {
    }

    public Procedure(String title, String description, String authority, String projectType, Integer estimatedDays) {
        this.title = title;
        this.description = description;
        this.authority = authority;
        this.projectType = projectType;
        this.estimatedDays = estimatedDays;
    }

    /** Ajoute un document requis en conservant l'ordre de la requête. */
    public void addDocument(ProcedureDocument document) {
        document.attachTo(this);
        document.setPosition(documents.size() + 1);
        documents.add(document);
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getAuthority() { return authority; }
    public String getProjectType() { return projectType; }
    public Integer getEstimatedDays() { return estimatedDays; }
    public List<ProcedureDocument> getDocuments() { return documents; }
}
