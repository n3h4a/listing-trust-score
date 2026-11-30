package com.n3h4a.trustscore.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.n3h4a.trustscore.checks.Finding;
import com.n3h4a.trustscore.checks.FindingCode;
import com.n3h4a.trustscore.checks.Severity;

class TrustScorerTest {

    private static Finding finding(Severity severity) {
        return Finding.of(FindingCode.PRICE_HIGH, severity, "test");
    }

    @Test
    void noFindingsIsFullScoreAndTrusted() {
        TrustScorer.ScoreResult result = TrustScorer.combine(List.of());
        assertThat(result.score()).isEqualTo(100);
        assertThat(result.band()).isEqualTo(TrustBand.TRUSTED);
    }

    @Test
    void minorFindingsStayTrusted() {
        TrustScorer.ScoreResult result = TrustScorer.combine(List.of(finding(Severity.LOW), finding(Severity.MEDIUM)));
        assertThat(result.score()).isEqualTo(80);
        assertThat(result.band()).isEqualTo(TrustBand.TRUSTED);
    }

    @Test
    void anyHighFindingPreventsTrusted() {
        TrustScorer.ScoreResult result = TrustScorer.combine(List.of(finding(Severity.HIGH)));
        assertThat(result.score()).isEqualTo(65);
        assertThat(result.band()).isEqualTo(TrustBand.REVIEW);
    }

    @Test
    void twoHighFindingsAreHighRisk() {
        TrustScorer.ScoreResult result = TrustScorer.combine(List.of(finding(Severity.HIGH), finding(Severity.HIGH)));
        assertThat(result.score()).isEqualTo(30);
        assertThat(result.band()).isEqualTo(TrustBand.HIGH_RISK);
    }

    @Test
    void scoreNeverGoesBelowZero() {
        List<Finding> many = List.of(finding(Severity.HIGH), finding(Severity.HIGH), finding(Severity.HIGH),
                finding(Severity.HIGH));
        assertThat(TrustScorer.combine(many).score()).isZero();
    }
}
