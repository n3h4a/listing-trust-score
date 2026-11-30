package com.n3h4a.trustscore.checks;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.n3h4a.trustscore.pricing.CarSpec;
import com.n3h4a.trustscore.pricing.PriceEstimate;

/**
 * Everything the checks need to judge one listing, gathered up front so each check is a pure function.
 *
 * @param registrationNumber the registration number as the dealer typed it, or null if not given
 */
public record ListingFacts(
        CarSpec spec,
        long askingPrice,
        String registrationNumber,
        boolean rcAvailable,
        LocalDate insuranceValidUntil,
        boolean serviceHistoryAvailable,
        LocalDate today,
        Optional<PriceEstimate> priceEstimate,
        List<DuplicateMatch> duplicates,
        DealerSnapshot dealer) {
}
