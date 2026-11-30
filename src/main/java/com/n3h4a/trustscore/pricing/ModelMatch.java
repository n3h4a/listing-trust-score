package com.n3h4a.trustscore.pricing;

/** How specific the price estimate is: exact model, brand average, or no market data at all. */
public enum ModelMatch {
    MODEL,
    MAKE,
    NONE
}
