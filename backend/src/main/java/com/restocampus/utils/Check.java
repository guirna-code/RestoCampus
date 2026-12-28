package com.restocampus.utils;

import com.restocampus.exceptions.ValidationException;
import java.math.BigDecimal;

public final class Check {
    private Check() {}
    public static void that(boolean valid) { if (!valid) throw new ValidationException(); }
    public static String text(String value) { return text(value, 120); }
    public static String text(String value, int limit) {
        that(value != null && !value.isBlank() && value.length() <= limit &&
                value.chars().noneMatch(Character::isISOControl));
        return value.strip();
    }
    public static BigDecimal amount(BigDecimal value, int scale, boolean allowZero) {
        that(value != null && value.signum() >= (allowZero ? 0 : 1) && value.scale() <= scale
                && value.scale() >= 0 && value.precision() - value.scale() <= 8);
        return value;
    }
}
