package com.n3h4a.trustscore.audit;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;

import org.springframework.stereotype.Service;

import com.n3h4a.trustscore.pricing.MarketDataLoader;
import com.n3h4a.trustscore.pricing.MarketListing;
import com.n3h4a.trustscore.pricing.PriceEstimate;
import com.n3h4a.trustscore.pricing.PriceModel;
import com.n3h4a.trustscore.pricing.PricingConfig.MarketData;
import com.n3h4a.trustscore.pricing.PricingProperties;

/**
 * Measures the price model honestly: shuffles the distinct listings with a fixed seed, trains on 80%,
 * and scores the other 20%. The production model is trained on everything; this one exists only to
 * report how well that approach generalises.
 */
@Service
public class ModelCardService {

    static final long SEED = 42;
    static final double TRAIN_SHARE = 0.8;

    private final MarketData marketData;
    private final PricingProperties pricing;
    private volatile ModelCardResponse cached;

    public ModelCardService(MarketData marketData, PricingProperties pricing) {
        this.marketData = marketData;
        this.pricing = pricing;
    }

    public ModelCardResponse modelCard() {
        ModelCardResponse result = cached;
        if (result == null) {
            result = evaluate();
            cached = result;
        }
        return result;
    }

    private ModelCardResponse evaluate() {
        List<MarketListing> shuffled = new ArrayList<>(MarketDataLoader.distinct(marketData.listings()));
        Collections.shuffle(shuffled, new Random(SEED));
        int cut = (int) (shuffled.size() * TRAIN_SHARE);
        List<MarketListing> train = shuffled.subList(0, cut);
        PriceModel model = PriceModel.fit(train, pricing.marketYear(), pricing.minCount());
        double band = Math.exp(2 * model.logStdDev());

        List<ModelCardResponse.Point> points = new ArrayList<>();
        List<Double> logActual = new ArrayList<>();
        List<Double> logError = new ArrayList<>();
        List<Double> pctError = new ArrayList<>();
        int inside = 0;
        for (MarketListing listing : shuffled.subList(cut, shuffled.size())) {
            Optional<PriceEstimate> estimate = model.estimate(listing.spec(), pricing.marketYear(), 1.0);
            if (estimate.isEmpty()) {
                continue;
            }
            long predicted = estimate.get().fairPrice();
            long actual = listing.sellingPrice();
            points.add(new ModelCardResponse.Point(listing.title(), actual, predicted));
            logActual.add(Math.log(actual));
            logError.add(Math.log(actual) - Math.log(predicted));
            pctError.add(Math.abs((double) predicted / actual - 1));
            if (actual >= estimate.get().lowerBound() && actual <= estimate.get().upperBound()) {
                inside++;
            }
        }
        double r2 = 1 - variance(logError) / variance(logActual);
        double[] sorted = pctError.stream().mapToDouble(Double::doubleValue).toArray();
        Arrays.sort(sorted);
        double median = sorted[sorted.length / 2];

        return new ModelCardResponse(train.size(), points.size(), round(r2, 3), round(median * 100, 1),
                round(100.0 * inside / points.size(), 1), round(band, 2), points);
    }

    private static double variance(List<Double> values) {
        double mean = values.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        return values.stream().mapToDouble(v -> (v - mean) * (v - mean)).sum() / values.size();
    }

    private static double round(double value, int places) {
        double scale = Math.pow(10, places);
        return Math.round(value * scale) / scale;
    }
}
