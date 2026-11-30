package com.n3h4a.trustscore.pricing;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PriceModelTest {

    private static List<MarketListing> listings;
    private static PriceModel model;

    @BeforeAll
    static void load() throws IOException {
        try (InputStream in = PriceModelTest.class.getResourceAsStream("/data/cardekho_listings.csv")) {
            listings = MarketDataLoader.distinct(MarketDataLoader.load(in));
        }
        model = PriceModel.fit(listings, 2020, 5);
    }

    @Test
    void datasetLoads() {
        assertThat(listings).hasSize(3577);
    }

    /** Train on 80%, test on the unseen 20%. */
    @Test
    void predictsUnseenListingsAccurately() {
        List<MarketListing> shuffled = new ArrayList<>(listings);
        Collections.shuffle(shuffled, new Random(42));
        int cut = (int) (shuffled.size() * 0.8);
        PriceModel holdoutModel = PriceModel.fit(shuffled.subList(0, cut), 2020, 5);
        List<MarketListing> test = shuffled.subList(cut, shuffled.size());

        double[] logErrors = new double[test.size()];
        double[] logActual = new double[test.size()];
        double[] pctErrors = new double[test.size()];
        int n = 0;
        for (MarketListing listing : test) {
            var estimate = holdoutModel.estimate(listing.spec(), 2020, 1.0);
            if (estimate.isEmpty()) {
                continue;
            }
            double actual = Math.log(listing.sellingPrice());
            logActual[n] = actual;
            logErrors[n] = actual - Math.log(estimate.get().fairPrice());
            pctErrors[n] = Math.abs((double) estimate.get().fairPrice() / listing.sellingPrice() - 1);
            n++;
        }
        double r2 = 1 - variance(logErrors, n) / variance(logActual, n);
        double[] sorted = Arrays.copyOf(pctErrors, n);
        Arrays.sort(sorted);
        double medianError = sorted[n / 2];

        assertThat(n).isGreaterThan((int) (test.size() * 0.95));
        assertThat(r2).as("R² on log price").isGreaterThan(0.85);
        assertThat(medianError).as("median absolute % error").isLessThan(0.20);
    }

    @Test
    void olderAndMoreDrivenCarsAreCheaper() {
        CarSpec base = new CarSpec("Maruti", "Swift VDI", 2016, 50_000, "Diesel", "Manual", "Dealer", OwnerCount.FIRST);
        CarSpec older = new CarSpec("Maruti", "Swift VDI", 2012, 50_000, "Diesel", "Manual", "Dealer", OwnerCount.FIRST);
        CarSpec driven = new CarSpec("Maruti", "Swift VDI", 2016, 150_000, "Diesel", "Manual", "Dealer", OwnerCount.FIRST);

        long basePrice = model.estimate(base, 2020, 1.0).orElseThrow().fairPrice();
        assertThat(model.estimate(older, 2020, 1.0).orElseThrow().fairPrice()).isLessThan(basePrice);
        assertThat(model.estimate(driven, 2020, 1.0).orElseThrow().fairPrice()).isLessThan(basePrice);
    }

    @Test
    void premiumModelIsPricedAboveHatchback() {
        CarSpec swift = new CarSpec("Maruti", "Swift VDI", 2016, 50_000, "Diesel", "Manual", "Dealer", OwnerCount.FIRST);
        CarSpec fortuner = new CarSpec("Toyota", "Fortuner 3.0", 2016, 50_000, "Diesel", "Manual", "Dealer",
                OwnerCount.FIRST);

        assertThat(model.estimate(fortuner, 2020, 1.0).orElseThrow().fairPrice())
                .isGreaterThan(2 * model.estimate(swift, 2020, 1.0).orElseThrow().fairPrice());
    }

    @Test
    void matchLevelReflectsAvailableData() {
        CarSpec known = new CarSpec("Maruti", "Swift VDI", 2016, 50_000, "Diesel", "Manual", "Dealer", OwnerCount.FIRST);
        CarSpec rareModel = new CarSpec("Maruti", "Imaginary X", 2016, 50_000, "Petrol", "Manual", "Dealer",
                OwnerCount.FIRST);
        CarSpec unknownBrand = new CarSpec("Lucid", "Air", 2022, 5_000, "Electric", "Automatic", "Dealer",
                OwnerCount.FIRST);

        assertThat(model.estimate(known, 2020, 1.0)).get().extracting(PriceEstimate::match).isEqualTo(ModelMatch.MODEL);
        assertThat(model.estimate(rareModel, 2020, 1.0)).get().extracting(PriceEstimate::match)
                .isEqualTo(ModelMatch.MAKE);
        assertThat(model.estimate(unknownBrand, 2020, 1.0)).isEmpty();
    }

    @Test
    void marketIndexScalesThePrice() {
        CarSpec car = new CarSpec("Hyundai", "i20 Asta", 2018, 30_000, "Petrol", "Manual", "Dealer", OwnerCount.FIRST);
        long base = model.estimate(car, 2020, 1.0).orElseThrow().fairPrice();
        long indexed = model.estimate(car, 2020, 1.25).orElseThrow().fairPrice();
        assertThat(indexed).isCloseTo(Math.round(base * 1.25), org.assertj.core.data.Offset.offset(1L));
    }

    private static double variance(double[] values, int n) {
        double mean = 0;
        for (int i = 0; i < n; i++) {
            mean += values[i];
        }
        mean /= n;
        double sum = 0;
        for (int i = 0; i < n; i++) {
            sum += (values[i] - mean) * (values[i] - mean);
        }
        return sum / n;
    }
}
