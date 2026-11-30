package com.n3h4a.trustscore.audit;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import org.springframework.stereotype.Service;

import com.n3h4a.trustscore.checks.DealerSnapshot;
import com.n3h4a.trustscore.checks.Finding;
import com.n3h4a.trustscore.checks.FindingCode;
import com.n3h4a.trustscore.checks.ListingFacts;
import com.n3h4a.trustscore.checks.MileageCheck;
import com.n3h4a.trustscore.checks.PriceCheck;
import com.n3h4a.trustscore.pricing.MarketDataLoader;
import com.n3h4a.trustscore.pricing.MarketListing;
import com.n3h4a.trustscore.pricing.PriceEstimate;
import com.n3h4a.trustscore.pricing.PriceModel;
import com.n3h4a.trustscore.pricing.PricingConfig.MarketData;

/**
 * Runs the price and odometer checks over every listing in the market dataset, as if each had just been
 * posted in the year the data was collected. The price model was trained on these same rows, so a flag
 * here means "far from what comparable cars on the same site were listed at".
 */
@Service
public class MarketAuditService {

    private static final int EXAMPLES_PER_CODE = 3;
    private static final DealerSnapshot NO_DEALER = new DealerSnapshot(0, "n/a", false, 0, 0, 0, 0);

    private final MarketData marketData;
    private final PriceModel priceModel;
    private final PriceCheck priceCheck;
    private final MileageCheck mileageCheck;
    private volatile MarketAuditResponse cached;

    public MarketAuditService(MarketData marketData, PriceModel priceModel, PriceCheck priceCheck,
                              MileageCheck mileageCheck) {
        this.marketData = marketData;
        this.priceModel = priceModel;
        this.priceCheck = priceCheck;
        this.mileageCheck = mileageCheck;
    }

    public MarketAuditResponse audit() {
        MarketAuditResponse result = cached;
        if (result == null) {
            result = run();
            cached = result;
        }
        return result;
    }

    private MarketAuditResponse run() {
        List<MarketListing> all = marketData.listings();
        List<MarketListing> distinct = MarketDataLoader.distinct(all);
        LocalDate listedOn = LocalDate.of(priceModel.marketYear(), 6, 30);

        Map<String, Integer> counts = new LinkedHashMap<>();
        Map<String, int[]> bySeller = new TreeMap<>();
        Map<String, List<MarketAuditResponse.Example>> examples = new TreeMap<>();

        for (MarketListing listing : distinct) {
            Optional<PriceEstimate> estimate = priceModel.estimate(listing.spec(), priceModel.marketYear(), 1.0);
            ListingFacts facts = new ListingFacts(listing.spec(), listing.sellingPrice(), null, true, null, true,
                    listedOn, estimate, List.of(), NO_DEALER);
            List<Finding> findings = new ArrayList<>(priceCheck.evaluate(facts));
            findings.addAll(mileageCheck.evaluate(facts));
            findings.removeIf(f -> f.code() == FindingCode.PRICE_UNVERIFIED);

            int[] seller = bySeller.computeIfAbsent(listing.spec().sellerType(), k -> new int[2]);
            seller[0]++;
            if (findings.isEmpty()) {
                continue;
            }
            seller[1]++;
            List<String> codes = findings.stream().map(f -> f.code().name()).toList();
            for (Finding finding : findings) {
                counts.merge(finding.code().name(), 1, Integer::sum);
                List<MarketAuditResponse.Example> list =
                        examples.computeIfAbsent(finding.code().name(), k -> new ArrayList<>());
                if (list.size() < EXAMPLES_PER_CODE) {
                    list.add(new MarketAuditResponse.Example(listing.title(), listing.spec().year(),
                            listing.spec().kmDriven(), listing.spec().sellerType(), listing.sellingPrice(),
                            estimate.map(PriceEstimate::fairPrice).orElse(null), codes));
                }
            }
        }

        Map<String, MarketAuditResponse.SellerTypeStats> sellerStats = new LinkedHashMap<>();
        bySeller.forEach((type, c) -> sellerStats.put(type, new MarketAuditResponse.SellerTypeStats(
                c[0], c[1], Math.round(1000.0 * c[1] / c[0]) / 10.0)));

        return new MarketAuditResponse(all.size(), distinct.size(), all.size() - distinct.size(), counts,
                sellerStats, examples);
    }
}
