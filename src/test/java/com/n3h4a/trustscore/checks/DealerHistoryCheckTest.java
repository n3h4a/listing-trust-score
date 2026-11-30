package com.n3h4a.trustscore.checks;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DealerHistoryCheckTest {

    private final DealerHistoryCheck check = new DealerHistoryCheck();

    private static DealerSnapshot dealer(long scored, long highRisk, int complaints, int pendingRc) {
        return new DealerSnapshot(1, "Pink City Motors", false, scored, highRisk, complaints, pendingRc);
    }

    @Test
    void cleanDealerHasNoFinding() {
        assertThat(check.evaluate(Facts.listing().dealer(dealer(50, 2, 0, 0)).build())).isEmpty();
    }

    @Test
    void pendingRcTransfersEscalateWithCount() {
        assertThat(check.evaluate(Facts.listing().dealer(dealer(0, 0, 0, 1)).build()))
                .singleElement().extracting(Finding::severity).isEqualTo(Severity.LOW);
        assertThat(check.evaluate(Facts.listing().dealer(dealer(0, 0, 0, 4)).build()))
                .singleElement().extracting(Finding::severity).isEqualTo(Severity.MEDIUM);
    }

    @Test
    void highShareOfRiskyListingsIsFlaggedOnlyWithEnoughHistory() {
        assertThat(check.evaluate(Facts.listing().dealer(dealer(20, 6, 0, 0)).build()))
                .singleElement().extracting(Finding::code).isEqualTo(FindingCode.DEALER_HIGH_RISK_HISTORY);
        assertThat(check.evaluate(Facts.listing().dealer(dealer(5, 4, 0, 0)).build())).isEmpty();
    }

    @Test
    void openComplaints() {
        assertThat(check.evaluate(Facts.listing().dealer(dealer(0, 0, 6, 0)).build()))
                .singleElement().satisfies(f -> {
                    assertThat(f.code()).isEqualTo(FindingCode.DEALER_OPEN_COMPLAINTS);
                    assertThat(f.severity()).isEqualTo(Severity.MEDIUM);
                });
    }
}
