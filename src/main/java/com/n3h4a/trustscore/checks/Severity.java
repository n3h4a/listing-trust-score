package com.n3h4a.trustscore.checks;

/** How much a finding lowers the trust score (out of 100). */
public enum Severity {
    HIGH(35),
    MEDIUM(15),
    LOW(5),
    INFO(0);

    private final int penalty;

    Severity(int penalty) {
        this.penalty = penalty;
    }

    public int penalty() {
        return penalty;
    }
}
