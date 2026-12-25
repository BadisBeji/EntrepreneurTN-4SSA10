package com.entrepreneurtn.finance.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface TransactionRepository extends JpaRepository<FinancialTransaction, Long> {

    /** owner nul = pas de filtre (ADMIN) ; from / to nuls = pas de borne (bornes incluses). */
    @Query("""
            select t from FinancialTransaction t
            where t.projectId = :projectId
              and (:owner is null or t.ownerId = :owner)
              and (:from is null or t.date >= :from)
              and (:to is null or t.date <= :to)
            order by t.date desc, t.id desc
            """)
    List<FinancialTransaction> search(@Param("projectId") Long projectId, @Param("owner") String owner,
                                      @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select coalesce(sum(t.amount), 0) from FinancialTransaction t
            where t.projectId = :projectId and t.type = :type
              and (:owner is null or t.ownerId = :owner)
            """)
    BigDecimal sum(@Param("projectId") Long projectId, @Param("owner") String owner,
                   @Param("type") FinancialTransaction.Type type);

    /** Proprietaire connu d'un projet (premiere transaction qui en a un), pour rattacher une depense issue d'un evenement. */
    @Query("select t.ownerId from FinancialTransaction t where t.projectId = :projectId and t.ownerId is not null order by t.id")
    List<String> ownersOf(@Param("projectId") Long projectId);
}
