package com.n3h4a.trustscore.checks;

import java.util.Map;

/**
 * One reason a listing's trust score went down, written so a buyer or a moderator can read it.
 *
 * @param evidence the numbers behind the finding, e.g. asking and fair price
 */
public record Finding(FindingCode code, Severity severity, String message, Map<String, Object> evidence) {

    public static Finding of(FindingCode code, Severity severity, String message) {
        return new Finding(code, severity, message, Map.of());
    }
}
