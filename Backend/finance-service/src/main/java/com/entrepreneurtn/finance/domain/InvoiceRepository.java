package com.entrepreneurtn.finance.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    /** owner nul = pas de filtre (ADMIN) ; status nul = tous les statuts. */
    @Query("""
            select i from Invoice i
            where i.projectId = :projectId
              and (:owner is null or i.ownerId = :owner)
              and (:status is null or i.status = :status)
            order by i.issueDate desc, i.id desc
            """)
    List<Invoice> search(@Param("projectId") Long projectId, @Param("owner") String owner,
                         @Param("status") Invoice.Status status);
}
