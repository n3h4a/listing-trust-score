package com.n3h4a.trustscore.checks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

/**
 * Flags a car that is already listed. The same registration under two dealers usually means one of them
 * does not have the car (a "phantom" listing used to collect leads or token money); the same dealer
 * posting it twice inflates inventory and clutters search.
 */
@Component
public class DuplicateCheck implements TrustCheck {

    @Override
    public List<Finding> evaluate(ListingFacts facts) {
        long dealerId = facts.dealer().dealerId();
        List<Long> otherDealer = new ArrayList<>();
        List<Long> sameDealer = new ArrayList<>();
        List<Long> fingerprint = new ArrayList<>();
        for (DuplicateMatch match : facts.duplicates()) {
            if (match.type() == DuplicateMatch.MatchType.REGISTRATION) {
                (match.dealerId() == dealerId ? sameDealer : otherDealer).add(match.listingId());
            } else {
                fingerprint.add(match.listingId());
            }
        }

        List<Finding> findings = new ArrayList<>();
        if (!otherDealer.isEmpty()) {
            findings.add(new Finding(FindingCode.DUPLICATE_REGISTRATION_OTHER_DEALER, Severity.HIGH,
                    "This registration number is already listed by another dealer. Only one of them can"
                            + " have the car.",
                    Map.of("listingIds", otherDealer)));
        }
        if (!sameDealer.isEmpty()) {
            findings.add(new Finding(FindingCode.DUPLICATE_REGISTRATION_SAME_DEALER, Severity.MEDIUM,
                    "The dealer already has an active listing for this registration number.",
                    Map.of("listingIds", sameDealer)));
        }
        if (!fingerprint.isEmpty()) {
            findings.add(new Finding(FindingCode.POSSIBLE_CLONED_LISTING, Severity.MEDIUM,
                    "Another active listing has the same model, year, fuel, gearbox and almost the same"
                            + " odometer reading but a different or missing registration number.",
                    Map.of("listingIds", fingerprint)));
        }
        return findings;
    }
}
