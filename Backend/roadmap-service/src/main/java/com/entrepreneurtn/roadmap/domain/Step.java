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

/** Une etape de la feuille de route. refId = id de l'objet lie dans le service du domaine (ex. id de la demarche legale). */
@Entity
@Table(name = "steps")
public class Step {

    public enum Domain { LEGAL, FINANCE, MARKETING }

    public enum Status { TODO, IN_PROGRESS, DONE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id")
    private Project project;

    @Column(nullable = false)
    private String title;

    @Column(length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Domain domain;

    @Column(nullable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.TODO;

    private Long refId;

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

    public Long getId() { return id; }
    public Project getProject() { return project; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Domain getDomain() { return domain; }
    public int getPosition() { return position; }
    public Status getStatus() { return status; }
    public Long getRefId() { return refId; }

    public void setStatus(Status status) { this.status = status; }
}
