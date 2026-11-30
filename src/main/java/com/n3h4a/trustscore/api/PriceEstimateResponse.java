package com.n3h4a.trustscore.api;

import com.n3h4a.trustscore.pricing.ModelMatch;

public record PriceEstimateResponse(
        long fairPrice,
        long normalRangeLow,
        long normalRangeHigh,
        ModelMatch basedOn,
        int comparableListings) {
}
