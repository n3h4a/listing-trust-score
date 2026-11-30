package com.n3h4a.trustscore.pricing;

import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PricingConfig {

    private static final Logger log = LoggerFactory.getLogger(PricingConfig.class);

    @Bean
    public MarketData marketData(PricingProperties properties) throws IOException {
        try (InputStream in = properties.dataset().getInputStream()) {
            return new MarketData(MarketDataLoader.load(in));
        }
    }

    @Bean
    public PriceModel priceModel(MarketData marketData, PricingProperties properties) {
        List<MarketListing> training = MarketDataLoader.distinct(marketData.listings());
        PriceModel model = PriceModel.fit(training, properties.marketYear(), properties.minCount());
        log.info("Price model trained on {} distinct listings, log-price std dev {}",
                model.trainingSize(), String.format("%.3f", model.logStdDev()));
        return model;
    }

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    /** The raw market dataset, duplicates included, as loaded from disk. */
    public record MarketData(List<MarketListing> listings) {
    }
}
