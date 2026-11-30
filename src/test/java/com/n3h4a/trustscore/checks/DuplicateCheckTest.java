package com.n3h4a.trustscore.checks;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.n3h4a.trustscore.checks.DuplicateMatch.MatchType;

class DuplicateCheckTest {

    private final DuplicateCheck check = new DuplicateCheck();

    @Test
    void noDuplicatesNoFinding() {
        assertThat(check.evaluate(Facts.listing().build())).isEmpty();
    }

    @Test
    void sameRegistrationAtAnotherDealerIsHigh() {
        List<Finding> findings = check.evaluate(Facts.listing()
                .duplicates(new DuplicateMatch(7, 2, MatchType.REGISTRATION)).build());

        assertThat(findings).singleElement().satisfies(f -> {
            assertThat(f.code()).isEqualTo(FindingCode.DUPLICATE_REGISTRATION_OTHER_DEALER);
            assertThat(f.severity()).isEqualTo(Severity.HIGH);
            assertThat(f.evidence()).containsEntry("listingIds", List.of(7L));
        });
    }

    @Test
    void repostBySameDealerIsMedium() {
        assertThat(check.evaluate(Facts.listing()
                .duplicates(new DuplicateMatch(7, 1, MatchType.REGISTRATION)).build()))
                .singleElement()
                .extracting(Finding::code)
                .isEqualTo(FindingCode.DUPLICATE_REGISTRATION_SAME_DEALER);
    }

    @Test
    void fingerprintMatchIsPossibleClone() {
        assertThat(check.evaluate(Facts.listing()
                .duplicates(new DuplicateMatch(9, 3, MatchType.FINGERPRINT)).build()))
                .singleElement()
                .extracting(Finding::code)
                .isEqualTo(FindingCode.POSSIBLE_CLONED_LISTING);
    }
}
