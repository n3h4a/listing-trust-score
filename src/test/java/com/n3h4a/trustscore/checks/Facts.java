package com.n3h4a.trustscore.checks;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.n3h4a.trustscore.pricing.CarSpec;
import com.n3h4a.trustscore.pricing.ModelMatch;
import com.n3h4a.trustscore.pricing.OwnerCount;
import com.n3h4a.trustscore.pricing.PriceEstimate;

/** Builder for ListingFacts with sensible defaults: a clean 2020 Swift listed in 2026. */
final class Facts {

    static final LocalDate TODAY = LocalDate.of(2026, 6, 15);

    private int year = 2020;
    private long km = 60_000;
    private long askingPrice = 500_000;
    private String registration = "RJ14CD1234";
    private boolean rc = true;
    private LocalDate insurance = TODAY.plusMonths(6);
    private boolean serviceHistory = true;
    private Optional<PriceEstimate> estimate = Optional.of(estimate(500_000, ModelMatch.MODEL));
    private List<DuplicateMatch> duplicates = List.of();
    private DealerSnapshot dealer = new DealerSnapshot(1, "Pink City Motors", false, 0, 0, 0, 0);

    static Facts listing() {
        return new Facts();
    }

    static PriceEstimate estimate(long fair, ModelMatch match) {
        double sigma = 0.28;
        double band = Math.exp(2 * sigma);
        return new PriceEstimate(fair, Math.round(fair / band), Math.round(fair * band), sigma, match, 40);
    }

    Facts year(int year) {
        this.year = year;
        return this;
    }

    Facts km(long km) {
        this.km = km;
        return this;
    }

    Facts askingPrice(long askingPrice) {
        this.askingPrice = askingPrice;
        return this;
    }

    Facts registration(String registration) {
        this.registration = registration;
        return this;
    }

    Facts rc(boolean rc) {
        this.rc = rc;
        return this;
    }

    Facts insurance(LocalDate insurance) {
        this.insurance = insurance;
        return this;
    }

    Facts serviceHistory(boolean serviceHistory) {
        this.serviceHistory = serviceHistory;
        return this;
    }

    Facts estimate(Optional<PriceEstimate> estimate) {
        this.estimate = estimate;
        return this;
    }

    Facts duplicates(DuplicateMatch... duplicates) {
        this.duplicates = List.of(duplicates);
        return this;
    }

    Facts dealer(DealerSnapshot dealer) {
        this.dealer = dealer;
        return this;
    }

    ListingFacts build() {
        CarSpec spec = new CarSpec("Maruti", "Swift VDI", year, km, "Diesel", "Manual", "Dealer", OwnerCount.FIRST);
        return new ListingFacts(spec, askingPrice, registration, rc, insurance, serviceHistory, TODAY, estimate,
                duplicates, dealer);
    }
}
