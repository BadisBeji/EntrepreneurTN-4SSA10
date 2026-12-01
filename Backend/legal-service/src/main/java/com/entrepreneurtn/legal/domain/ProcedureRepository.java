package com.entrepreneurtn.legal.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProcedureRepository extends JpaRepository<Procedure, Long> {

    List<Procedure> findAllByOrderByTitleAsc();

    List<Procedure> findByProjectTypeIgnoreCaseOrderByTitleAsc(String projectType);

    boolean existsByTitleIgnoreCaseAndProjectTypeIgnoreCase(String title, String projectType);
}
