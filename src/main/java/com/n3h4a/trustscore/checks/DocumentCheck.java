package com.n3h4a.trustscore.checks;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

/** Checks the paperwork that decides whether ownership can actually be transferred to the buyer. */
@Component
public class DocumentCheck implements TrustCheck {

    @Override
    public List<Finding> evaluate(ListingFacts facts) {
        List<Finding> findings = new ArrayList<>();
        Optional<String> registration = RegistrationNumber.normalise(facts.registrationNumber());
        if (registration.isPresent() && !RegistrationNumber.isValid(registration.get())) {
            findings.add(Finding.of(FindingCode.INVALID_REGISTRATION_NUMBER, Severity.MEDIUM,
                    "\"" + facts.registrationNumber() + "\" is not a valid Indian registration number."));
        }
        if (!facts.rcAvailable()) {
            findings.add(Finding.of(FindingCode.RC_NOT_AVAILABLE, Severity.HIGH,
                    "The registration certificate (RC) is not available. Without it ownership cannot be"
                            + " transferred, and the seller keeps getting the car's challans."));
        }
        if (facts.insuranceValidUntil() == null || facts.insuranceValidUntil().isBefore(facts.today())) {
            findings.add(Finding.of(FindingCode.INSURANCE_EXPIRED, Severity.LOW,
                    "Insurance has expired or was not provided."));
        }
        if (!facts.serviceHistoryAvailable()) {
            findings.add(Finding.of(FindingCode.NO_SERVICE_HISTORY, Severity.INFO,
                    "No service history provided, so the odometer reading cannot be cross-checked."));
        }
        return findings;
    }
}
