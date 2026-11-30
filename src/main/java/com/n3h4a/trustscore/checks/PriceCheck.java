package com.n3h4a.trustscore.checks;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.n3h4a.trustscore.pricing.ModelMatch;
import com.n3h4a.trustscore.pricing.PriceEstimate;

/**
 * Compares the asking price with the fair price for similar cars.
 *
 * <p>A price far below market is the classic bait in used-car fraud (advance-payment and token-amount
 * scams); a price far above it wastes buyers' time and erodes trust in the platform's prices.
 * The cut-off is two standard deviations of the price model's error, so the threshold widens
 * automatically where prices are harder to predict.
 */
@Component
public class PriceCheck implements TrustCheck {

    static final double Z_LIMIT = 2.0;

    @Override
    public List<Finding> evaluate(ListingFacts facts) {
        if (facts.priceEstimate().isEmpty()) {
            return List.of(Finding.of(FindingCode.PRICE_UNVERIFIED, Severity.LOW,
                    "No market data for " + facts.spec().make() + ", so the price could not be checked."));
        }
        PriceEstimate estimate = facts.priceEstimate().get();
        double ratio = (double) facts.askingPrice() / estimate.fairPrice();
        double z = Math.log(ratio) / estimate.logStdDev();
        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("askingPrice", facts.askingPrice());
        evidence.put("fairPrice", estimate.fairPrice());
        evidence.put("normalRangeLow", estimate.lowerBound());
        evidence.put("normalRangeHigh", estimate.upperBound());
        evidence.put("askingToFairRatio", Math.round(ratio * 100) / 100.0);
        evidence.put("basedOn", estimate.match() == ModelMatch.MODEL
                ? estimate.comparableCount() + " listings of the same model"
                : "average for the brand (model not in market data)");

        if (z < -Z_LIMIT) {
            int percentBelow = (int) Math.round((1 - ratio) * 100);
            return List.of(new Finding(FindingCode.PRICE_TOO_LOW, adjust(Severity.HIGH, estimate),
                    "Asking " + Rupees.format(facts.askingPrice()) + " is " + percentBelow
                            + "% below the fair price of " + Rupees.format(estimate.fairPrice())
                            + ". Prices this far below market are a common bait in used-car scams.",
                    evidence));
        }
        if (z > Z_LIMIT) {
            int percentAbove = (int) Math.round((ratio - 1) * 100);
            return List.of(new Finding(FindingCode.PRICE_HIGH, adjust(Severity.MEDIUM, estimate),
                    "Asking " + Rupees.format(facts.askingPrice()) + " is " + percentAbove
                            + "% above the fair price of " + Rupees.format(estimate.fairPrice()) + ".",
                    evidence));
        }
        return List.of();
    }

    /** A brand-level estimate is less certain than a model-level one, so its findings weigh less. */
    private static Severity adjust(Severity severity, PriceEstimate estimate) {
        if (estimate.match() == ModelMatch.MODEL) {
            return severity;
        }
        return switch (severity) {
            case HIGH -> Severity.MEDIUM;
            case MEDIUM -> Severity.LOW;
            default -> severity;
        };
    }
}
