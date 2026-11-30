package com.n3h4a.trustscore.api;

import java.time.Instant;
import java.util.List;

import com.n3h4a.trustscore.checks.Finding;
import com.n3h4a.trustscore.scoring.TrustBand;

/**
 * @param listingId       null for a dry-run check that was not saved
 * @param fairPrice       null when the brand is not in the market data
 * @param normalRangeLow  prices between low and high are not flagged by the price check
 */
public record TrustReportResponse(
        Long listingId,
        int score,
        TrustBand band,
        Long fairPrice,
        Long normalRangeLow,
        Long normalRangeHigh,
        List<Finding> findings,
        Instant createdAt) {
}
