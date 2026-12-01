package com.entrepreneurtn.legal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Document exigé pour une démarche (pièce d'identité, statuts notariés, ...). */
@Entity
@Table(name = "procedure_documents")
public class ProcedureDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "procedure_id", nullable = false)
    private Procedure procedure;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false)
    private boolean mandatory;

    @Column(nullable = false)
    private int position;

    protected ProcedureDocument() {
    }

    public ProcedureDocument(String name, boolean mandatory) {
        this.name = name;
        this.mandatory = mandatory;
    }

    void attachTo(Procedure procedure) {
        this.procedure = procedure;
    }

    void setPosition(int position) {
        this.position = position;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public boolean isMandatory() { return mandatory; }
    public int getPosition() { return position; }
}
