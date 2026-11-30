package com.n3h4a.trustscore.api;

import java.time.LocalDate;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import com.n3h4a.trustscore.pricing.OwnerCount;

public record CreateListingRequest(
        @NotNull Long dealerId,
        @NotBlank @Size(max = 60) String make,
        @NotBlank @Size(max = 120) String model,
        @NotNull @Min(1980) Integer year,
        @NotNull @PositiveOrZero @Max(2_000_000) Long kmDriven,
        @NotBlank @Pattern(regexp = "(?i)petrol|diesel|cng|lpg|electric") String fuel,
        @NotBlank @Pattern(regexp = "(?i)manual|automatic") String transmission,
        @NotNull OwnerCount owners,
        @NotNull @Positive @Max(1_000_000_000) Long askingPrice,
        @Size(max = 20) String registrationNumber,
        @NotNull Boolean rcAvailable,
        LocalDate insuranceValidUntil,
        @NotNull Boolean serviceHistoryAvailable) {
}
