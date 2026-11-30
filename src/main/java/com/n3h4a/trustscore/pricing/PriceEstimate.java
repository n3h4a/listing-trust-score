package com.n3h4a.trustscore.pricing;

/**
 * A fair-price estimate for a car.
 *
 * @param fairPrice       most likely market price, in rupees
 * @param lowerBound      lower edge of the normal price range (fair price shrunk by two standard deviations)
 * @param upperBound      upper edge of the normal price range
 * @param logStdDev       standard deviation of the model's error on the log-price scale
 * @param match           how specific the estimate is
 * @param comparableCount how many market listings of the same model the model was trained on
 */
public record PriceEstimate(
        long fairPrice,
        long lowerBound,
        long upperBound,
        double logStdDev,
        ModelMatch match,
        int comparableCount) {
}
