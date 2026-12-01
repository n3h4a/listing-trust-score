package com.n3h4a.trustscore.pricing;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.apache.commons.math3.stat.regression.OLSMultipleLinearRegression;

/**
 * Linear regression on log(price), trained on market listings.
 *
 * <p>Features: car age, age squared, log of km driven, number of owners, and one-hot columns for fuel,
 * transmission, seller type and model. Models with too few listings fall back to a per-brand column,
 * so a rare model is priced like an average car of its brand.
 *
 * <p>Working on log(price) makes the error multiplicative: the model is "about 16% off" for a
 * ₹3 lakh hatchback and a ₹30 lakh SUV alike, which is how buyers think about over- and under-pricing.
 */
public final class PriceModel {

    static final int MAX_AGE = 30;
    private static final String MAKE_PREFIX = "make:";

    private final int marketYear;
    private final CategoricalFeature fuel;
    private final CategoricalFeature transmission;
    private final CategoricalFeature sellerType;
    private final CategoricalFeature modelKey;
    private final Map<String, Integer> listingsPerKey;
    private final double[] coefficients;
    private final double logStdDev;
    private final int trainingSize;

    private PriceModel(int marketYear, CategoricalFeature fuel, CategoricalFeature transmission,
                       CategoricalFeature sellerType, CategoricalFeature modelKey,
                       Map<String, Integer> listingsPerKey, double[] coefficients, double logStdDev,
                       int trainingSize) {
        this.marketYear = marketYear;
        this.fuel = fuel;
        this.transmission = transmission;
        this.sellerType = sellerType;
        this.modelKey = modelKey;
        this.listingsPerKey = listingsPerKey;
        this.coefficients = coefficients;
        this.logStdDev = logStdDev;
        this.trainingSize = trainingSize;
    }

    /**
     * Trains the model.
     *
     * @param listings   market data
     * @param marketYear the year the market data was collected; car age is measured from it
     * @param minCount   fewest listings a category needs to get its own column
     */
    public static PriceModel fit(List<MarketListing> listings, int marketYear, int minCount) {
        if (listings.size() < 50) {
            throw new IllegalArgumentException("Need at least 50 listings to train, got " + listings.size());
        }
        Map<String, Long> modelCounts = new HashMap<>();
        listings.forEach(l -> modelCounts.merge(l.spec().modelKey(), 1L, Long::sum));
        java.util.function.Function<MarketListing, String> trainingKey = l -> {
            String key = l.spec().modelKey();
            return modelCounts.get(key) >= minCount ? key : MAKE_PREFIX + l.spec().makeKey();
        };

        CategoricalFeature fuel = CategoricalFeature.fit(listings, l -> l.spec().fuel(), minCount);
        CategoricalFeature transmission = CategoricalFeature.fit(listings, l -> l.spec().transmission(), minCount);
        CategoricalFeature sellerType = CategoricalFeature.fit(listings, l -> l.spec().sellerType(), minCount);
        CategoricalFeature modelKey = CategoricalFeature.fit(listings, trainingKey, minCount);

        Map<String, Integer> listingsPerKey = new HashMap<>();
        listings.forEach(l -> listingsPerKey.merge(trainingKey.apply(l), 1, Integer::sum));

        PriceModel shell = new PriceModel(marketYear, fuel, transmission, sellerType, modelKey,
                listingsPerKey, null, 0, listings.size());

        double[][] x = new double[listings.size()][];
        double[] y = new double[listings.size()];
        for (int i = 0; i < listings.size(); i++) {
            MarketListing listing = listings.get(i);
            x[i] = shell.features(listing.spec(), trainingKey.apply(listing), marketYear);
            y[i] = Math.log(listing.sellingPrice());
        }
        OLSMultipleLinearRegression ols = new OLSMultipleLinearRegression();
        ols.newSampleData(y, x);
        double[] beta = ols.estimateRegressionParameters();
        double sigma = ols.estimateRegressionStandardError();

        return new PriceModel(marketYear, fuel, transmission, sellerType, modelKey,
                Map.copyOf(listingsPerKey), beta, sigma, listings.size());
    }

    /**
     * Estimates the fair price of a car.
     *
     * @param spec        the car
     * @param currentYear the year the car is listed in, used to work out its age
     * @param marketIndex multiplier from market-data prices to today's prices (1.0 = no adjustment)
     * @return the estimate, or empty when the brand is not in the market data at all
     */
    public Optional<PriceEstimate> estimate(CarSpec spec, int currentYear, double marketIndex) {
        String key;
        ModelMatch match;
        if (modelKey.knows(spec.modelKey())) {
            key = spec.modelKey();
            match = ModelMatch.MODEL;
        } else if (modelKey.knows(MAKE_PREFIX + spec.makeKey())) {
            key = MAKE_PREFIX + spec.makeKey();
            match = ModelMatch.MAKE;
        } else {
            return Optional.empty();
        }
        double[] x = features(spec, key, currentYear);
        double logPrice = coefficients[0];
        for (int i = 0; i < x.length; i++) {
            logPrice += coefficients[i + 1] * x[i];
        }
        double fair = Math.exp(logPrice) * marketIndex;
        double band = Math.exp(2 * logStdDev);
        return Optional.of(new PriceEstimate(
                Math.round(fair),
                Math.round(fair / band),
                Math.round(fair * band),
                logStdDev,
                match,
                listingsPerKey.getOrDefault(key, 0)));
    }

    private double[] features(CarSpec spec, String key, int referenceYear) {
        int width = 4 + fuel.width() + transmission.width() + sellerType.width() + modelKey.width();
        double[] x = new double[width];
        double age = Math.max(0, Math.min(MAX_AGE, referenceYear - spec.year()));
        x[0] = age;
        x[1] = age * age;
        x[2] = Math.log1p(Math.max(0, spec.kmDriven()));
        x[3] = spec.owners().ordinalValue();
        int offset = 4;
        fuel.encode(spec.fuel(), x, offset);
        offset += fuel.width();
        transmission.encode(spec.transmission(), x, offset);
        offset += transmission.width();
        sellerType.encode(spec.sellerType(), x, offset);
        offset += sellerType.width();
        modelKey.encode(key, x, offset);
        return x;
    }

    /**
     * Everything needed to reproduce {@link #estimate} elsewhere. The static browser demo loads this
     * as JSON, and a test checks the two implementations agree.
     */
    public ModelParams params() {
        return new ModelParams(marketYear, MAX_AGE, MAKE_PREFIX, logStdDev, coefficients.clone(), fuel.params(),
                transmission.params(), sellerType.params(), modelKey.params(), listingsPerKey);
    }

    public record CategoricalParams(String baseline, List<String> columns) {
    }

    public record ModelParams(int marketYear, int maxAge, String makePrefix, double logStdDev,
                              double[] coefficients, CategoricalParams fuel, CategoricalParams transmission,
                              CategoricalParams sellerType, CategoricalParams modelKey,
                              Map<String, Integer> listingsPerKey) {
    }

    public double logStdDev() {
        return logStdDev;
    }

    public int trainingSize() {
        return trainingSize;
    }

    public int marketYear() {
        return marketYear;
    }
}
