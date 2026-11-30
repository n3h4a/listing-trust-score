package com.n3h4a.trustscore.pricing;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

/**
 * @param dataset     CSV of market listings to train the price model on
 * @param marketYear  year the market data was collected
 * @param minCount    fewest listings a model needs to get its own price column
 * @param marketIndex multiplier from market-data prices to today's prices; 1.0 means no adjustment
 */
@ConfigurationProperties("trust.pricing")
public record PricingProperties(Resource dataset, int marketYear, int minCount, double marketIndex) {
}
