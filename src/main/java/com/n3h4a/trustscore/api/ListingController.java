package com.n3h4a.trustscore.api;

import java.net.URI;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.n3h4a.trustscore.scoring.TrustBand;
import com.n3h4a.trustscore.service.ListingService;

@RestController
@RequestMapping("/api/v1/listings")
public class ListingController {

    private final ListingService service;

    public ListingController(ListingService service) {
        this.service = service;
    }

    /** Publishes a listing and returns its trust report. */
    @PostMapping
    public ResponseEntity<CreatedListingResponse> create(@Valid @RequestBody CreateListingRequest request) {
        CreatedListingResponse created = service.create(request);
        return ResponseEntity.created(URI.create("/api/v1/listings/" + created.listing().id())).body(created);
    }

    /** Scores a listing without saving it, so a dealer can fix problems before publishing. */
    @PostMapping("/check")
    public TrustReportResponse check(@Valid @RequestBody CreateListingRequest request) {
        return service.check(request);
    }

    @GetMapping("/{id}")
    public ListingResponse get(@PathVariable long id) {
        return service.get(id);
    }

    @GetMapping("/{id}/trust-report")
    public TrustReportResponse trustReport(@PathVariable long id) {
        return service.latestReport(id);
    }

    /** Moderation queue, e.g. {@code ?band=HIGH_RISK}. */
    @GetMapping
    public Page<ListingResponse> byBand(@RequestParam TrustBand band,
                                        @PageableDefault(size = 20, sort = "createdAt",
                                                direction = Sort.Direction.DESC) Pageable pageable) {
        return service.byBand(band, pageable);
    }

    @PostMapping("/{id}/remove")
    public ListingResponse remove(@PathVariable long id) {
        return service.remove(id);
    }
}
