package com.entrepreneurtn.funding.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import com.entrepreneurtn.funding.domain.Types.Kind;
import java.util.List;

public interface ProgramRepository extends JpaRepository<FundingProgram, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from FundingProgram p where p.id = :id")
    java.util.Optional<FundingProgram> lockById(@org.springframework.data.repository.query.Param("id") Long id);
    List<FundingProgram> findByActiveTrue();
    List<FundingProgram> findByActiveTrueAndKind(Kind kind);
}
