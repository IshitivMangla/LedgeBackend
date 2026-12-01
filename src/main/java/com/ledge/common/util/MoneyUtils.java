package com.ledge.common.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Centralized BigDecimal helpers enforcing 4-decimal internal storage scale
 * and 2-decimal display/GST rounding.
 */
public final class MoneyUtils {
    public static final int SCALE = 4;
    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
    public static final BigDecimal HUNDRED = new BigDecimal("100");

    private MoneyUtils() {}

    public static BigDecimal scale(BigDecimal value) {
        if (value == null) {
            return ZERO;
        }
        return value.setScale(SCALE, RoundingMode.HALF_UP);
    }

    public static BigDecimal round2(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal percentage(BigDecimal base, BigDecimal ratePercent) {
        if (base == null || ratePercent == null) {
            return ZERO;
        }
        return base.multiply(ratePercent)
                .divide(HUNDRED, SCALE, RoundingMode.HALF_UP);
    }

    public static boolean isZero(BigDecimal value) {
        return value == null || value.compareTo(BigDecimal.ZERO) == 0;
    }

    public static boolean isPositive(BigDecimal value) {
        return value != null && value.compareTo(BigDecimal.ZERO) > 0;
    }
}
