package com.entrepreneurtn.funding.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import com.entrepreneurtn.funding.domain.Types.Kind;
import com.entrepreneurtn.funding.domain.Types.ProjectType;

@Entity
@Table(name = "funding_programs")
public class FundingProgram {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(nullable = false, length = 150)
    public String name;
    @Column(nullable = false, length = 150)
    public String organization;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    public Kind kind;
    @Column(precision = 12, scale = 3)
    public BigDecimal minAmount;
    @Column(precision = 12, scale = 3)
    public BigDecimal maxAmount;
    @Column(name = "eligible_project_types", nullable = false, length = 60)
    private String projectTypes;
    @Column(length = 2000)
    public String description;
    @Column(length = 300)
    public String infoUrl;
    @Column(nullable = false)
    public boolean toVerify = true;
    @Column(nullable = false)
    public boolean active = true;

    public Long getId() { return id; }
    public String getName() { return name; }

    public Set<ProjectType> types() {
        return Arrays.stream(projectTypes.split(",")).map(ProjectType::valueOf).collect(Collectors.toSet());
    }
    public void setTypes(Set<ProjectType> types) {
        projectTypes = types.stream().map(Enum::name).sorted().collect(Collectors.joining(","));
    }
}
