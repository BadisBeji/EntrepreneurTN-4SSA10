package com.entrepreneurtn.marketing.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WatchEntryRepository extends JpaRepository<WatchEntry, Long> {

    List<WatchEntry> findByCompetitorIdOrderById(Long competitorId);
}
