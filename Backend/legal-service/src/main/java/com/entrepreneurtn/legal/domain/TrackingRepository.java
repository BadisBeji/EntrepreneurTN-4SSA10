package com.entrepreneurtn.legal.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TrackingRepository extends JpaRepository<Tracking, Long> {

    boolean existsByProjectIdAndProcedureId(Long projectId, Long procedureId);

    List<Tracking> findByProjectIdOrderByIdAsc(Long projectId);

    /** Utilisé à la réception de ProjectDeleted (roadmap-service) ; renvoie le nombre de suivis supprimés. */
    @Modifying
    @Query("delete from Tracking t where t.projectId = :projectId")
    int deleteByProjectId(@Param("projectId") Long projectId);
}
