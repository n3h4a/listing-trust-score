package com.n3h4a.trustscore.site;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.core.io.ClassPathResource;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.n3h4a.trustscore.audit.MarketAuditService;
import com.n3h4a.trustscore.audit.ModelCardService;
import com.n3h4a.trustscore.checks.MileageCheck;
import com.n3h4a.trustscore.checks.PriceCheck;
import com.n3h4a.trustscore.pricing.MarketDataLoader;
import com.n3h4a.trustscore.pricing.CarSpec;
import com.n3h4a.trustscore.pricing.MarketListing;
import com.n3h4a.trustscore.pricing.OwnerCount;
import com.n3h4a.trustscore.pricing.PriceModel;
import com.n3h4a.trustscore.pricing.PricingConfig.MarketData;
import com.n3h4a.trustscore.pricing.PricingProperties;

/**
 * Writes the data the static browser demo needs: the trained price model's parameters, the market audit
 * and the model card. Run with {@code ./mvnw -q exec:java} or from the {@code pages} workflow:
 * {@code java -cp target/classes:... com.n3h4a.trustscore.site.StaticDemoExporter site/data}.
 */
public final class StaticDemoExporter {

    private StaticDemoExporter() {
    }

    public static void main(String[] args) throws IOException {
        Path out = Path.of(args.length > 0 ? args[0] : "target/site/data");
        Files.createDirectories(out);

        PricingProperties pricing = new PricingProperties(
                new ClassPathResource("data/cardekho_listings.csv"), 2020, 5, 1.0);
        List<MarketListing> listings;
        try (InputStream in = pricing.dataset().getInputStream()) {
            listings = MarketDataLoader.load(in);
        }
        MarketData marketData = new MarketData(listings);
        PriceModel model = PriceModel.fit(MarketDataLoader.distinct(listings), pricing.marketYear(),
                pricing.minCount());

        ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        json.writeValue(out.resolve("model.json").toFile(), model.params());
        json.writeValue(out.resolve("audit.json").toFile(),
                new MarketAuditService(marketData, model, new PriceCheck(), new MileageCheck()).audit());
        json.writeValue(out.resolve("model-card.json").toFile(),
                new ModelCardService(marketData, pricing).modelCard());
        json.writeValue(out.resolve("parity.json").toFile(), parityCases(listings, model));
        System.out.println("Static demo data written to " + out.toAbsolutePath());
    }

    /**
     * Reference estimates the browser engine must reproduce exactly: every 10th market listing, priced as
     * if listed in 2026, plus a model the market data lacks (brand fallback) and an unknown brand.
     */
    private static List<Map<String, Object>> parityCases(List<MarketListing> listings, PriceModel model) {
        List<CarSpec> specs = new ArrayList<>();
        for (int i = 0; i < listings.size(); i += 10) {
            specs.add(listings.get(i).spec());
        }
        specs.add(new CarSpec("Maruti", "Imaginary X", 2018, 30_000, "Petrol", "Manual", "Dealer", OwnerCount.FIRST));
        specs.add(new CarSpec("Lucid", "Air", 2022, 5_000, "Electric", "Automatic", "Dealer", OwnerCount.FIRST));
        List<Map<String, Object>> cases = new ArrayList<>();
        for (CarSpec spec : specs) {
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("spec", Map.of("make", spec.make(), "model", spec.model(), "year", spec.year(),
                    "kmDriven", spec.kmDriven(), "fuel", spec.fuel(), "transmission", spec.transmission(),
                    "sellerType", spec.sellerType(), "owners", spec.owners().name()));
            c.put("expected", model.estimate(spec, 2026, 1.0).orElse(null));
            cases.add(c);
        }
        return cases;
    }
}
