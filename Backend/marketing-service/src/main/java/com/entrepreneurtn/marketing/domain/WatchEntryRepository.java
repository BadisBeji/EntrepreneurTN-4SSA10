package com.entrepreneurtn.marketing.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface WatchEntryRepository extends JpaRepository<WatchEntry, Long> {

    @Query("""
            SELECT w FROM WatchEntry w
            WHERE w.competitorId = :competitorId
            ORDER BY CASE WHEN w.observedAt IS NULL THEN 1 ELSE 0 END, w.observedAt DESC, w.id DESC
            """)
    List<WatchEntry> findByCompetitorIdNewestFirst(@Param("competitorId") Long competitorId);

    void deleteByCompetitorIdIn(Collection<Long> competitorIds);
}
