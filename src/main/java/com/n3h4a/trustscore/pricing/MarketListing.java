package com.n3h4a.trustscore.pricing;

/** One row of historical market data: a car and the price it was listed at. */
public record MarketListing(String title, CarSpec spec, long sellingPrice) {
}
