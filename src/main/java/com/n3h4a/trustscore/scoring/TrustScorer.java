package com.n3h4a.trustscore.scoring;

import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Component;

import com.n3h4a.trustscore.checks.Finding;
import com.n3h4a.trustscore.checks.ListingFacts;
import com.n3h4a.trustscore.checks.Severity;
import com.n3h4a.trustscore.checks.TrustCheck;

/**
 * Runs every check and turns the findings into a score out of 100.
 * Each finding subtracts its severity's penalty; a listing with any HIGH finding can never be TRUSTED.
 */
@Component
public class TrustScorer {

    static final int TRUSTED_MIN = 80;
    static final int REVIEW_MIN = 50;

    private final List<TrustCheck> checks;

    public TrustScorer(List<TrustCheck> checks) {
        this.checks = List.copyOf(checks);
    }

    public ScoreResult score(ListingFacts facts) {
        List<Finding> findings = checks.stream()
                .flatMap(check -> check.evaluate(facts).stream())
                .sorted(Comparator.comparing(Finding::severity))
                .toList();
        return combine(findings);
    }

    static ScoreResult combine(List<Finding> findings) {
        int penalty = findings.stream().mapToInt(f -> f.severity().penalty()).sum();
        int score = Math.max(0, 100 - penalty);
        boolean anyHigh = findings.stream().anyMatch(f -> f.severity() == Severity.HIGH);
        TrustBand band;
        if (score >= TRUSTED_MIN && !anyHigh) {
            band = TrustBand.TRUSTED;
        } else if (score >= REVIEW_MIN) {
            band = TrustBand.REVIEW;
        } else {
            band = TrustBand.HIGH_RISK;
        }
        return new ScoreResult(score, band, findings);
    }

    public record ScoreResult(int score, TrustBand band, List<Finding> findings) {
    }
}
