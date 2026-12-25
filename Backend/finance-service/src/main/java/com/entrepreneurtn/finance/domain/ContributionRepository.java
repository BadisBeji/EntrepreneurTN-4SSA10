package com.entrepreneurtn.finance.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ContributionRepository extends JpaRepository<CapitalContribution, Long> {

    /** owner nul = pas de filtre (ADMIN). */
    @Query("""
            select c from CapitalContribution c
            where c.projectId = :projectId and (:owner is null or c.ownerId = :owner)
            order by c.contributionDate, c.id
            """)
    List<CapitalContribution> search(@Param("projectId") Long projectId, @Param("owner") String owner);

    @Query("select c.ownerId from CapitalContribution c where c.projectId = :projectId order by c.id")
    List<String> ownersOf(@Param("projectId") Long projectId);
}
