package com.entrepreneurtn.marketing.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CompetitorRepository extends JpaRepository<Competitor, Long> {

    List<Competitor> findByProjectIdOrderById(Long projectId);

    void deleteByProjectId(Long projectId);
}
