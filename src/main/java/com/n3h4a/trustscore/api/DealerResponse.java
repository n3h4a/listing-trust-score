package com.n3h4a.trustscore.api;

public record DealerResponse(
        long id,
        String name,
        String city,
        boolean trustmarkCertified,
        int openComplaints,
        int pendingRcTransfers,
        long listings,
        long highRiskListings) {
}
