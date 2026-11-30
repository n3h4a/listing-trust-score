package com.n3h4a.trustscore.checks;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DocumentCheckTest {

    private final DocumentCheck check = new DocumentCheck();

    @Test
    void completePaperworkHasNoFinding() {
        assertThat(check.evaluate(Facts.listing().build())).isEmpty();
    }

    @Test
    void missingRcIsHigh() {
        assertThat(check.evaluate(Facts.listing().rc(false).build()))
                .singleElement()
                .satisfies(f -> {
                    assertThat(f.code()).isEqualTo(FindingCode.RC_NOT_AVAILABLE);
                    assertThat(f.severity()).isEqualTo(Severity.HIGH);
                });
    }

    @Test
    void malformedRegistrationIsFlagged() {
        assertThat(check.evaluate(Facts.listing().registration("RJ-ABC").build()))
                .extracting(Finding::code)
                .containsExactly(FindingCode.INVALID_REGISTRATION_NUMBER);
    }

    @Test
    void missingRegistrationIsNotAFormatError() {
        assertThat(check.evaluate(Facts.listing().registration(null).build())).isEmpty();
    }

    @Test
    void expiredInsuranceAndNoServiceHistory() {
        assertThat(check.evaluate(Facts.listing()
                .insurance(Facts.TODAY.minusDays(1))
                .serviceHistory(false)
                .build()))
                .extracting(Finding::code)
                .containsExactly(FindingCode.INSURANCE_EXPIRED, FindingCode.NO_SERVICE_HISTORY);
    }
}
