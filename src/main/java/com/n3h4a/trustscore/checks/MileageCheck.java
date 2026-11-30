package com.n3h4a.trustscore.checks;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

/**
 * Checks whether the odometer reading is believable for the car's age.
 *
 * <p>Indian private cars typically cover 8,000-15,000 km a year. A reading far below that on an
 * older car is the usual sign of a rolled-back odometer; a reading far above it usually means
 * taxi or fleet use, which buyers deserve to know.
 */
@Component
public class MileageCheck implements TrustCheck {

    static final int MIN_AGE_FOR_LOW_CHECK = 3;
    static final long LOW_KM_PER_YEAR = 1_500;
    static final long NEAR_ZERO_KM = 1_000;
    static final long HIGH_KM_PER_YEAR = 40_000;

    @Override
    public List<Finding> evaluate(ListingFacts facts) {
        int age = facts.today().getYear() - facts.spec().year();
        long km = facts.spec().kmDriven();
        long kmPerYear = km / Math.max(age, 1);
        Map<String, Object> evidence = Map.of("ageYears", age, "kmDriven", km, "kmPerYear", kmPerYear);

        if (age >= 2 && km < NEAR_ZERO_KM) {
            return List.of(new Finding(FindingCode.ODOMETER_SUSPICIOUSLY_LOW, Severity.HIGH,
                    "Only " + km + " km on a " + age + "-year-old car. The odometer may have been tampered with"
                            + " or the reading entered wrongly.",
                    evidence));
        }
        if (age >= MIN_AGE_FOR_LOW_CHECK && kmPerYear < LOW_KM_PER_YEAR) {
            return List.of(new Finding(FindingCode.ODOMETER_SUSPICIOUSLY_LOW, Severity.MEDIUM,
                    "About " + kmPerYear + " km a year over " + age + " years is far below the usual"
                            + " 8,000-15,000 km. Ask for service records to confirm the reading.",
                    evidence));
        }
        if (kmPerYear > HIGH_KM_PER_YEAR) {
            return List.of(new Finding(FindingCode.MILEAGE_VERY_HIGH, Severity.LOW,
                    "About " + kmPerYear + " km a year suggests taxi or fleet use.",
                    evidence));
        }
        return List.of();
    }
}
