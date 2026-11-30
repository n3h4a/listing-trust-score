package com.n3h4a.trustscore.checks;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.n3h4a.trustscore.pricing.ModelMatch;

class PriceCheckTest {

    private final PriceCheck check = new PriceCheck();

    @Test
    void priceNearFairValueHasNoFinding() {
        assertThat(check.evaluate(Facts.listing().askingPrice(520_000).build())).isEmpty();
    }

    @Test
    void priceFarBelowMarketIsHighSeverity() {
        List<Finding> findings = check.evaluate(Facts.listing().askingPrice(250_000).build());

        assertThat(findings).singleElement().satisfies(f -> {
            assertThat(f.code()).isEqualTo(FindingCode.PRICE_TOO_LOW);
            assertThat(f.severity()).isEqualTo(Severity.HIGH);
            assertThat(f.message()).contains("₹2,50,000", "50% below", "₹5,00,000");
            assertThat(f.evidence()).containsEntry("fairPrice", 500_000L);
        });
    }

    @Test
    void priceFarAboveMarketIsMediumSeverity() {
        List<Finding> findings = check.evaluate(Facts.listing().askingPrice(1_000_000).build());

        assertThat(findings).singleElement().satisfies(f -> {
            assertThat(f.code()).isEqualTo(FindingCode.PRICE_HIGH);
            assertThat(f.severity()).isEqualTo(Severity.MEDIUM);
        });
    }

    @Test
    void justInsideTheNormalRangeHasNoFinding() {
        // Two standard deviations of 0.28 on the log scale is a factor of about 1.75.
        assertThat(check.evaluate(Facts.listing().askingPrice(290_000).build())).isEmpty();
        assertThat(check.evaluate(Facts.listing().askingPrice(860_000).build())).isEmpty();
    }

    @Test
    void brandLevelEstimateLowersSeverity() {
        List<Finding> findings = check.evaluate(Facts.listing()
                .estimate(Optional.of(Facts.estimate(500_000, ModelMatch.MAKE)))
                .askingPrice(250_000)
                .build());

        assertThat(findings).singleElement().extracting(Finding::severity).isEqualTo(Severity.MEDIUM);
    }

    @Test
    void unknownBrandIsReportedAsUnverified() {
        List<Finding> findings = check.evaluate(Facts.listing().estimate(Optional.empty()).build());

        assertThat(findings).singleElement().extracting(Finding::code).isEqualTo(FindingCode.PRICE_UNVERIFIED);
    }
}
