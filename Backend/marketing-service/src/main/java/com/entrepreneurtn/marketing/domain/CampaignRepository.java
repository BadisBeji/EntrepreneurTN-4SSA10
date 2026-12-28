package com.entrepreneurtn.marketing.domain;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

public interface CampaignRepository extends JpaRepository<Campaign, Long> {

    List<Campaign> findByProjectIdOrderById(Long projectId);

    List<Campaign> findByProjectIdAndStatusOrderById(Long projectId, Campaign.Status status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Campaign> findForUpdateById(Long id);

    void deleteByProjectId(Long projectId);
}
