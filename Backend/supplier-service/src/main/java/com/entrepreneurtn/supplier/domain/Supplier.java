package com.entrepreneurtn.supplier.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

/** Fournisseur d'un projet. L'identifiant est un ObjectId MongoDB, vu comme un texte. */
@Document("suppliers")
@CompoundIndex(name = "project_owner", def = "{'projectId': 1, 'ownerId': 1}")
public class Supplier {

    @Id
    private String id;
    private final Long projectId;
    private final String ownerId;
    private final String name;
    private final String category;
    private final String contactEmail;
    private final String phone;
    private final String notes;

    public Supplier(Long projectId, String ownerId, String name, String category, String contactEmail,
                    String phone, String notes) {
        this.projectId = projectId;
        this.ownerId = ownerId;
        this.name = name;
        this.category = category;
        this.contactEmail = contactEmail;
        this.phone = phone;
        this.notes = notes;
    }

    public String getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public String getName() {
        return name;
    }

    public String getCategory() {
        return category;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public String getPhone() {
        return phone;
    }

    public String getNotes() {
        return notes;
    }
}
