package com.n3h4a.trustscore.checks;

/**
 * What the platform knows about a dealer when a new listing comes in.
 *
 * @param scoredListings      listings by this dealer that already have a trust report
 * @param highRiskListings    how many of those were rated HIGH_RISK
 * @param openComplaints      unresolved buyer or seller complaints
 * @param pendingRcTransfers  sold cars whose registration (RC) is still in the previous owner's name
 *                            more than 60 days after the sale
 */
public record DealerSnapshot(
        long dealerId,
        String name,
        boolean trustmarkCertified,
        long scoredListings,
        long highRiskListings,
        int openComplaints,
        int pendingRcTransfers) {
}
