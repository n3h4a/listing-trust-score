package com.n3h4a.trustscore.pricing;

import java.util.Locale;

/** Number of previous owners, as CarDekho labels it on a listing. */
public enum OwnerCount {
    TEST_DRIVE_CAR(0),
    FIRST(1),
    SECOND(2),
    THIRD(3),
    FOURTH_OR_MORE(4);

    private final int ordinalValue;

    OwnerCount(int ordinalValue) {
        this.ordinalValue = ordinalValue;
    }

    public int ordinalValue() {
        return ordinalValue;
    }

    /** Parses the labels used in the CarDekho dataset, e.g. "Second Owner". */
    public static OwnerCount fromLabel(String label) {
        String normalised = label.trim().toLowerCase(Locale.ROOT);
        return switch (normalised) {
            case "test drive car" -> TEST_DRIVE_CAR;
            case "first owner" -> FIRST;
            case "second owner" -> SECOND;
            case "third owner" -> THIRD;
            case "fourth & above owner" -> FOURTH_OR_MORE;
            default -> throw new IllegalArgumentException("Unknown owner label: " + label);
        };
    }
}
