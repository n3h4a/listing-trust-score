package com.n3h4a.trustscore.audit;

import java.util.List;
import java.util.Map;

/**
 * What the checks find when run over the whole public CarDekho dataset.
 *
 * @param exactDuplicateRows rows identical in every column to an earlier row
 * @param examplesByFinding  up to three example listings for each kind of finding
 * @param flaggedBySellerType for each seller type, how many distinct rows got at least one price or
 *                            odometer finding
 */
public record MarketAuditResponse(
        int totalRows,
        int distinctRows,
        int exactDuplicateRows,
        Map<String, Integer> findingCounts,
        Map<String, SellerTypeStats> flaggedBySellerType,
        Map<String, List<Example>> examplesByFinding) {

    public record SellerTypeStats(int rows, int flaggedRows, double flaggedPercent) {
    }

    public record Example(String title, int year, long kmDriven, String sellerType, long askingPrice,
                          Long fairPrice, List<String> findings) {
    }
}
