package com.n3h4a.trustscore.checks;

import java.util.List;

/** One independent rule. Returns nothing when the listing looks fine. */
public interface TrustCheck {

    List<Finding> evaluate(ListingFacts facts);
}
