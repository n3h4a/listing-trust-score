package com.n3h4a.trustscore.demo;

import java.time.LocalDate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.n3h4a.trustscore.api.CreateDealerRequest;
import com.n3h4a.trustscore.api.CreateListingRequest;
import com.n3h4a.trustscore.api.DealerResponse;
import com.n3h4a.trustscore.api.DealerSignalsRequest;
import com.n3h4a.trustscore.pricing.OwnerCount;
import com.n3h4a.trustscore.service.DealerService;
import com.n3h4a.trustscore.service.ListingService;

/**
 * Seeds two dealers and a few listings when the {@code demo} profile is active, so the demo page has
 * something to show: a certified dealer with a clean car, and a dealer with a poor record.
 * Runs only on an empty database.
 */
@Component
@Profile("demo")
public class DemoData implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoData.class);

    private final DealerService dealers;
    private final ListingService listings;

    public DemoData(DealerService dealers, ListingService listings) {
        this.dealers = dealers;
        this.listings = listings;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!dealers.list().isEmpty()) {
            return;
        }
        DealerResponse certified = dealers.create(new CreateDealerRequest("Pink City Motors", "Jaipur", true));
        DealerResponse risky = dealers.create(new CreateDealerRequest("Quick Cash Cars", "Jaipur", false));
        dealers.updateSignals(risky.id(), new DealerSignalsRequest(2, 3));
        LocalDate insurance = LocalDate.now().plusMonths(8);

        listings.create(new CreateListingRequest(certified.id(), "Hyundai", "Creta 1.6 SX", 2019, 58_000L,
                "Diesel", "Manual", OwnerCount.FIRST, 1_150_000L, "RJ14 CX 4821", true, insurance, true));
        listings.create(new CreateListingRequest(certified.id(), "Maruti", "Swift VDI", 2018, 64_000L,
                "Diesel", "Manual", OwnerCount.FIRST, 520_000L, "RJ14 AB 1001", true, insurance, true));
        listings.create(new CreateListingRequest(risky.id(), "Honda", "City 1.5 V MT", 2017, 4_200L,
                "Petrol", "Manual", OwnerCount.SECOND, 610_000L, "RJ20 KD 7310", true, null, false));
        listings.create(new CreateListingRequest(risky.id(), "Maruti", "Swift VDI", 2018, 64_300L,
                "Diesel", "Manual", OwnerCount.FIRST, 210_000L, null, false, null, false));
        log.info("Demo data loaded: 2 dealers, 4 listings");
    }
}
