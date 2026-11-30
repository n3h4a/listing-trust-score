package com.n3h4a.trustscore.checks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

/**
 * Looks at the dealer's track record. Pending RC transfers are the most common complaint against
 * used-car platforms: the seller has been paid but the car is still in their name, so they keep
 * receiving its traffic challans.
 */
@Component
public class DealerHistoryCheck implements TrustCheck {

    static final int MIN_LISTINGS_FOR_HISTORY = 10;
    static final double HIGH_RISK_SHARE_LIMIT = 0.20;

    @Override
    public List<Finding> evaluate(ListingFacts facts) {
        DealerSnapshot dealer = facts.dealer();
        List<Finding> findings = new ArrayList<>();

        if (dealer.pendingRcTransfers() > 0) {
            Severity severity = dealer.pendingRcTransfers() >= 3 ? Severity.MEDIUM : Severity.LOW;
            findings.add(new Finding(FindingCode.DEALER_PENDING_RC_TRANSFERS, severity,
                    dealer.name() + " has " + dealer.pendingRcTransfers()
                            + " sold car(s) whose RC is still not transferred after 60 days.",
                    Map.of("pendingRcTransfers", dealer.pendingRcTransfers())));
        }
        if (dealer.openComplaints() > 0) {
            Severity severity = dealer.openComplaints() >= 5 ? Severity.MEDIUM : Severity.LOW;
            findings.add(new Finding(FindingCode.DEALER_OPEN_COMPLAINTS, severity,
                    dealer.name() + " has " + dealer.openComplaints() + " unresolved complaint(s).",
                    Map.of("openComplaints", dealer.openComplaints())));
        }
        if (dealer.scoredListings() >= MIN_LISTINGS_FOR_HISTORY) {
            double share = (double) dealer.highRiskListings() / dealer.scoredListings();
            if (share > HIGH_RISK_SHARE_LIMIT) {
                findings.add(new Finding(FindingCode.DEALER_HIGH_RISK_HISTORY, Severity.MEDIUM,
                        Math.round(share * 100) + "% of this dealer's previous listings were rated high risk.",
                        Map.of("scoredListings", dealer.scoredListings(),
                                "highRiskListings", dealer.highRiskListings())));
            }
        }
        return findings;
    }
}
