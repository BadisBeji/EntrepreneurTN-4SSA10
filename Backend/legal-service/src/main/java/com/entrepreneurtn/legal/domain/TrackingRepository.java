package com.entrepreneurtn.legal.domain;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TrackingRepository extends JpaRepository<Tracking, Long> {

    boolean existsByProjectIdAndProcedureId(Long projectId, Long procedureId);
}
