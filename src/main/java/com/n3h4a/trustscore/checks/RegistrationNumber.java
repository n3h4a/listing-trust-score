package com.n3h4a.trustscore.checks;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** Indian vehicle registration numbers: state series (RJ14CD1234) and Bharat series (22BH1234AB). */
public final class RegistrationNumber {

    private static final Pattern STATE_SERIES = Pattern.compile("^[A-Z]{2}\\d{1,2}[A-Z]{0,3}\\d{4}$");
    private static final Pattern BHARAT_SERIES = Pattern.compile("^\\d{2}BH\\d{4}[A-Z]{1,2}$");

    private RegistrationNumber() {
    }

    /** Upper-cases and strips spaces, dashes and dots, e.g. "rj-14 cd 1234" becomes "RJ14CD1234". */
    public static Optional<String> normalise(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(raw.toUpperCase(Locale.ROOT).replaceAll("[\\s.\\-]", ""));
    }

    public static boolean isValid(String normalised) {
        return STATE_SERIES.matcher(normalised).matches() || BHARAT_SERIES.matcher(normalised).matches();
    }
}
