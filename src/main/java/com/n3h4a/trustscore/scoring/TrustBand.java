package com.n3h4a.trustscore.scoring;

/** What the platform should do with the listing. */
public enum TrustBand {
    /** Publish normally; can show a trust badge. */
    TRUSTED,
    /** Publish, but queue for a moderator to look at the findings. */
    REVIEW,
    /** Hold back from search until a moderator clears it. */
    HIGH_RISK
}
