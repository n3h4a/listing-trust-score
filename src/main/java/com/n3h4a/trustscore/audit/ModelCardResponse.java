package com.n3h4a.trustscore.audit;

import java.util.List;

/**
 * How accurate the price model is on listings it never saw during training.
 *
 * @param r2                    R² on log price for the held-out listings
 * @param medianErrorPercent    median of |predicted / actual - 1|, in percent
 * @param withinNormalRange     share of held-out listings inside the price check's normal range, in percent
 * @param normalRangeFactor     the normal range is fair price ÷ this factor to fair price × this factor
 * @param points                every held-out listing: actual and predicted price
 */
public record ModelCardResponse(
        int trainingRows,
        int holdoutRows,
        double r2,
        double medianErrorPercent,
        double withinNormalRange,
        double normalRangeFactor,
        List<Point> points) {

    public record Point(String title, long actualPrice, long predictedPrice) {
    }
}
