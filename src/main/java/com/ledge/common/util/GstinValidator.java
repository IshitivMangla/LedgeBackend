package com.ledge.common.util;

import java.util.regex.Pattern;

public final class GstinValidator {
    private static final Pattern GSTIN_PATTERN =
            Pattern.compile("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$");
    private static final Pattern PAN_PATTERN =
            Pattern.compile("^[A-Z]{5}[0-9]{4}[A-Z]{1}$");

    private GstinValidator() {}

    public static boolean isValidGstin(String gstin) {
        return gstin != null && GSTIN_PATTERN.matcher(gstin.trim().toUpperCase()).matches();
    }

    public static boolean isValidPan(String pan) {
        return pan != null && PAN_PATTERN.matcher(pan.trim().toUpperCase()).matches();
    }

    public static String extractStateCode(String gstin) {
        if (!isValidGstin(gstin)) {
            return null;
        }
        return gstin.trim().substring(0, 2);
    }
}
