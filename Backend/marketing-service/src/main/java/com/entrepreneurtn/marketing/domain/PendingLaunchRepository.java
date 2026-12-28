package com.entrepreneurtn.marketing.domain;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface PendingLaunchRepository extends JpaRepository<PendingLaunch, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PendingLaunch> findFirstByOrderByIdAsc();

    void deleteByProjectId(Long projectId);
}
