package com.n3h4a.trustscore.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** Operational signals fed in from the complaints and RC-transfer systems. */
public record DealerSignalsRequest(
        @NotNull @PositiveOrZero Integer openComplaints,
        @NotNull @PositiveOrZero Integer pendingRcTransfers) {
}
