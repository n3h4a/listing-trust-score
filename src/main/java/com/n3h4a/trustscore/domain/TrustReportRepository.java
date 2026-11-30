package com.n3h4a.trustscore.domain;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TrustReportRepository extends JpaRepository<TrustReport, Long> {

    Optional<TrustReport> findFirstByListingIdOrderByCreatedAtDescIdDesc(Long listingId);
}
