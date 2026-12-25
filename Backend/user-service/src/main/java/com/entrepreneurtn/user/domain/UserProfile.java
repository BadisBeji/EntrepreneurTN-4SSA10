package com.entrepreneurtn.user.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "user_profiles")
public class UserProfile {

    @Id
    @Column(name = "user_id", length = 36)
    private String userId;

    @Column(length = 30)
    private String phone;

    @Column(length = 150)
    private String company;

    @Column(length = 100)
    private String region;

    @Column(length = 500)
    private String bio;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserProfile() {
    }

    public String getUserId() { return userId; }
    public String getPhone() { return phone; }
    public String getCompany() { return company; }
    public String getRegion() { return region; }
    public String getBio() { return bio; }
    public Instant getUpdatedAt() { return updatedAt; }
}
