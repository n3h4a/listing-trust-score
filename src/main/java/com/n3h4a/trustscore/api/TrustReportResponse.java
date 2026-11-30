package com.n3h4a.trustscore.api;

import java.time.Instant;
import java.util.List;

import com.n3h4a.trustscore.checks.Finding;
import com.n3h4a.trustscore.scoring.TrustBand;

/** @param listingId null for a dry-run check that was not saved */
public record TrustReportResponse(
        Long listingId,
        int score,
        TrustBand band,
        Long fairPrice,
        List<Finding> findings,
        Instant createdAt) {
}
