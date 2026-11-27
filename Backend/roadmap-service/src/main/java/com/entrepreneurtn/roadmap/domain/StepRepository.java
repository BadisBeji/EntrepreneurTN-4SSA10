package com.entrepreneurtn.roadmap.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StepRepository extends JpaRepository<Step, Long> {

    List<Step> findByProjectIdOrderByPosition(Long projectId);

    List<Step> findByProjectIdAndStatusOrderByPosition(Long projectId, Step.Status status);

    Optional<Step> findFirstByProjectIdAndDomainAndRefId(Long projectId, Step.Domain domain, Long refId);

    Optional<Step> findFirstByProjectIdAndDomainAndStatusNotOrderByPosition(Long projectId, Step.Domain domain, Step.Status status);
}
