package com.n3h4a.trustscore.api;

import com.n3h4a.trustscore.domain.Listing;
import com.n3h4a.trustscore.domain.ListingStatus;
import com.n3h4a.trustscore.pricing.OwnerCount;
import com.n3h4a.trustscore.scoring.TrustBand;

public record ListingResponse(
        long id,
        long dealerId,
        String make,
        String model,
        int year,
        long kmDriven,
        String fuel,
        String transmission,
        OwnerCount owners,
        long askingPrice,
        String registrationNumber,
        ListingStatus status,
        int trustScore,
        TrustBand trustBand) {

    public static ListingResponse from(Listing listing) {
        return new ListingResponse(listing.getId(), listing.getDealer().getId(), listing.getMake(),
                listing.getModel(), listing.getYear(), listing.getKmDriven(), listing.getFuel(),
                listing.getTransmission(), listing.getOwners(), listing.getAskingPrice(),
                listing.getRegistrationNumber(), listing.getStatus(), listing.getTrustScore(),
                listing.getTrustBand());
    }
}
