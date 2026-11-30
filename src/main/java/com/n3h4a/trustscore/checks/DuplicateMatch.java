package com.n3h4a.trustscore.checks;

/** Another active listing that looks like the same car. */
public record DuplicateMatch(long listingId, long dealerId, MatchType type) {

    public enum MatchType {
        /** Same registration number. */
        REGISTRATION,
        /** Same model, year, fuel and transmission with an almost identical odometer reading. */
        FINGERPRINT
    }
}
