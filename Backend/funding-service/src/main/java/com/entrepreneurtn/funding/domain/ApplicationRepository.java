package com.entrepreneurtn.funding.domain;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import com.entrepreneurtn.funding.domain.Types.Status;
import java.util.Collection;
import java.util.List;

public interface ApplicationRepository extends JpaRepository<FundingApplication, Long> {
    boolean existsByProjectIdAndProgramIdAndStatusIn(Long projectId, Long programId, Collection<Status> statuses);
    List<FundingApplication> findByProjectIdAndOwnerId(Long projectId, String ownerId);
    List<FundingApplication> findByProjectIdAndOwnerIdAndStatus(Long projectId, String ownerId, Status status);
    @Modifying
    @Query("delete from FundingApplication a where a.projectId = :projectId")
    void deleteForProject(@Param("projectId") Long projectId);
}
