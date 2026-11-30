package com.n3h4a.trustscore.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.n3h4a.trustscore.api.CreateListingRequest;
import com.n3h4a.trustscore.api.CreatedListingResponse;
import com.n3h4a.trustscore.api.ListingResponse;
import com.n3h4a.trustscore.api.TrustReportResponse;
import com.n3h4a.trustscore.checks.DealerSnapshot;
import com.n3h4a.trustscore.checks.DuplicateMatch;
import com.n3h4a.trustscore.checks.Finding;
import com.n3h4a.trustscore.checks.ListingFacts;
import com.n3h4a.trustscore.checks.RegistrationNumber;
import com.n3h4a.trustscore.domain.Dealer;
import com.n3h4a.trustscore.domain.DealerRepository;
import com.n3h4a.trustscore.domain.Listing;
import com.n3h4a.trustscore.domain.ListingRepository;
import com.n3h4a.trustscore.domain.ListingStatus;
import com.n3h4a.trustscore.domain.TrustReport;
import com.n3h4a.trustscore.domain.TrustReportRepository;
import com.n3h4a.trustscore.pricing.CarSpec;
import com.n3h4a.trustscore.pricing.PriceEstimate;
import com.n3h4a.trustscore.pricing.PriceModel;
import com.n3h4a.trustscore.pricing.PricingProperties;
import com.n3h4a.trustscore.scoring.TrustBand;
import com.n3h4a.trustscore.scoring.TrustScorer;
import com.n3h4a.trustscore.scoring.TrustScorer.ScoreResult;

@Service
public class ListingService {

    /** Two odometer readings within 1% of each other count as "the same". */
    static final double FINGERPRINT_KM_TOLERANCE = 0.01;

    private final DealerRepository dealers;
    private final ListingRepository listings;
    private final TrustReportRepository reports;
    private final PriceModel priceModel;
    private final PricingProperties pricing;
    private final TrustScorer scorer;
    private final Clock clock;

    public ListingService(DealerRepository dealers, ListingRepository listings, TrustReportRepository reports,
                          PriceModel priceModel, PricingProperties pricing, TrustScorer scorer, Clock clock) {
        this.dealers = dealers;
        this.listings = listings;
        this.reports = reports;
        this.priceModel = priceModel;
        this.pricing = pricing;
        this.scorer = scorer;
        this.clock = clock;
    }

    /** Scores a new listing and saves both the listing and its trust report. */
    @Transactional
    public CreatedListingResponse create(CreateListingRequest request) {
        Dealer dealer = dealer(request.dealerId());
        Evaluation evaluation = evaluate(request, dealer);

        Listing listing = new Listing(dealer, evaluation.spec(), request.askingPrice(),
                evaluation.registration().orElse(null), request.rcAvailable(), request.insuranceValidUntil(),
                request.serviceHistoryAvailable());
        listing.applyScore(evaluation.result().score(), evaluation.result().band());
        listings.save(listing);

        TrustReport report = reports.save(new TrustReport(listing, evaluation.result().score(),
                evaluation.result().band(), evaluation.fairPrice(), evaluation.result().findings(),
                Instant.now(clock)));
        return new CreatedListingResponse(ListingResponse.from(listing), toResponse(report));
    }

    /** Scores a listing without saving it, so a dealer can fix problems before publishing. */
    @Transactional(readOnly = true)
    public TrustReportResponse check(CreateListingRequest request) {
        Evaluation evaluation = evaluate(request, dealer(request.dealerId()));
        return response(null, evaluation.result().score(), evaluation.result().band(), evaluation.fairPrice(),
                evaluation.result().findings(), Instant.now(clock));
    }

    @Transactional(readOnly = true)
    public ListingResponse get(long id) {
        return ListingResponse.from(listing(id));
    }

    @Transactional(readOnly = true)
    public TrustReportResponse latestReport(long listingId) {
        listing(listingId);
        return reports.findFirstByListingIdOrderByCreatedAtDescIdDesc(listingId)
                .map(this::toResponse)
                .orElseThrow(() -> new NotFoundException("No trust report for listing " + listingId));
    }

    /** The moderation queue: active listings in one band, newest first. */
    @Transactional(readOnly = true)
    public Page<ListingResponse> byBand(TrustBand band, Pageable pageable) {
        return listings.findByStatusAndTrustBand(ListingStatus.ACTIVE, band, pageable).map(ListingResponse::from);
    }

    /** Takes a listing out of the market, e.g. once the car is sold, so it no longer counts as a duplicate. */
    @Transactional
    public ListingResponse remove(long id) {
        Listing listing = listing(id);
        listing.remove();
        return ListingResponse.from(listing);
    }

    private Evaluation evaluate(CreateListingRequest request, Dealer dealer) {
        LocalDate today = LocalDate.now(clock);
        if (request.year() > today.getYear() + 1) {
            throw new InvalidRequestException("year " + request.year() + " is in the future");
        }
        CarSpec spec = new CarSpec(request.make().trim(), request.model().trim(), request.year(),
                request.kmDriven(), request.fuel(), request.transmission(),
                dealer.isTrustmarkCertified() ? "Trustmark Dealer" : "Dealer", request.owners());
        Optional<String> registration = RegistrationNumber.normalise(request.registrationNumber());
        Optional<PriceEstimate> estimate = priceModel.estimate(spec, today.getYear(), pricing.marketIndex());

        ListingFacts facts = new ListingFacts(spec, request.askingPrice(), request.registrationNumber(),
                request.rcAvailable(), request.insuranceValidUntil(), request.serviceHistoryAvailable(), today,
                estimate, duplicates(spec, registration), snapshot(dealer));
        ScoreResult result = scorer.score(facts);
        Long fairPrice = estimate.map(PriceEstimate::fairPrice).orElse(null);
        return new Evaluation(spec, registration, result, fairPrice);
    }

    private List<DuplicateMatch> duplicates(CarSpec spec, Optional<String> registration) {
        List<DuplicateMatch> matches = new ArrayList<>();
        registration.ifPresent(reg -> listings.findActiveByRegistration(reg).forEach(ref ->
                matches.add(new DuplicateMatch(ref.getListingId(), ref.getDealerId(),
                        DuplicateMatch.MatchType.REGISTRATION))));

        long km = spec.kmDriven();
        long tolerance = Math.round(km * FINGERPRINT_KM_TOLERANCE);
        listings.findActiveFingerprintMatches(spec.modelKey(), spec.year(), spec.fuel(), spec.transmission(),
                        km - tolerance, km + tolerance).stream()
                .filter(ref -> registration.isEmpty() || ref.getRegistrationNumber() == null
                        || !Objects.equals(registration.get(), ref.getRegistrationNumber()))
                .forEach(ref -> matches.add(new DuplicateMatch(ref.getListingId(), ref.getDealerId(),
                        DuplicateMatch.MatchType.FINGERPRINT)));
        return matches;
    }

    private DealerSnapshot snapshot(Dealer dealer) {
        return new DealerSnapshot(dealer.getId(), dealer.getName(), dealer.isTrustmarkCertified(),
                listings.countByDealerId(dealer.getId()),
                listings.countByDealerIdAndTrustBand(dealer.getId(), TrustBand.HIGH_RISK),
                dealer.getOpenComplaints(), dealer.getPendingRcTransfers());
    }

    private Dealer dealer(long id) {
        return dealers.findById(id).orElseThrow(() -> new NotFoundException("Dealer " + id + " not found"));
    }

    private Listing listing(long id) {
        return listings.findById(id).orElseThrow(() -> new NotFoundException("Listing " + id + " not found"));
    }

    private TrustReportResponse toResponse(TrustReport report) {
        return response(report.getListing().getId(), report.getScore(), report.getBand(), report.getFairPrice(),
                report.getFindings(), report.getCreatedAt());
    }

    /** Adds the normal price range: the fair price shrunk or stretched by two standard deviations. */
    private TrustReportResponse response(Long listingId, int score, TrustBand band, Long fairPrice,
                                         List<Finding> findings, Instant createdAt) {
        Long low = null;
        Long high = null;
        if (fairPrice != null) {
            double factor = Math.exp(2 * priceModel.logStdDev());
            low = Math.round(fairPrice / factor);
            high = Math.round(fairPrice * factor);
        }
        return new TrustReportResponse(listingId, score, band, fairPrice, low, high, findings, createdAt);
    }

    private record Evaluation(CarSpec spec, Optional<String> registration, ScoreResult result, Long fairPrice) {
    }
}
