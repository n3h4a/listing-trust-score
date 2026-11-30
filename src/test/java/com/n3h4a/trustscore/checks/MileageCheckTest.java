package com.n3h4a.trustscore.checks;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MileageCheckTest {

    private final MileageCheck check = new MileageCheck();

    @Test
    void normalUsageHasNoFinding() {
        assertThat(check.evaluate(Facts.listing().year(2020).km(60_000).build())).isEmpty();
    }

    @Test
    void nearZeroKmOnOlderCarIsHigh() {
        assertThat(check.evaluate(Facts.listing().year(2021).km(400).build()))
                .singleElement()
                .satisfies(f -> {
                    assertThat(f.code()).isEqualTo(FindingCode.ODOMETER_SUSPICIOUSLY_LOW);
                    assertThat(f.severity()).isEqualTo(Severity.HIGH);
                });
    }

    @Test
    void veryLowYearlyUsageIsMedium() {
        // 6 years, 6,000 km = 1,000 km a year
        assertThat(check.evaluate(Facts.listing().year(2020).km(6_000).build()))
                .singleElement()
                .satisfies(f -> {
                    assertThat(f.code()).isEqualTo(FindingCode.ODOMETER_SUSPICIOUSLY_LOW);
                    assertThat(f.severity()).isEqualTo(Severity.MEDIUM);
                    assertThat(f.evidence()).containsEntry("kmPerYear", 1_000L);
                });
    }

    @Test
    void lowKmOnNearlyNewCarIsFine() {
        assertThat(check.evaluate(Facts.listing().year(2025).km(900).build())).isEmpty();
        assertThat(check.evaluate(Facts.listing().year(2024).km(2_500).build())).isEmpty();
    }

    @Test
    void taxiLevelUsageIsLow() {
        assertThat(check.evaluate(Facts.listing().year(2022).km(200_000).build()))
                .singleElement()
                .satisfies(f -> {
                    assertThat(f.code()).isEqualTo(FindingCode.MILEAGE_VERY_HIGH);
                    assertThat(f.severity()).isEqualTo(Severity.LOW);
                });
    }
}
