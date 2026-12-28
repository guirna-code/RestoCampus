package com.restocampus.functional;

import com.restocampus.model.Commande;
import java.math.*;
import java.util.function.BiFunction;

public final class Discounts {
    private Discounts() {}
    private static final BiFunction<Commande, BigDecimal, BigDecimal> RATE =
            (c, r) -> c.getTotal().multiply(r).setScale(2, RoundingMode.HALF_UP);
    public static final RegleRemise STUDENT = c -> RATE.apply(c, new BigDecimal("0.05"));
    public static final RegleRemise PROMO = c -> RATE.apply(c, new BigDecimal("0.10"));
    public static RegleRemise forCode(String code) {
        Validator<String> valid = v -> v == null || v.isBlank() || "CAMPUS10".equalsIgnoreCase(v);
        valid.check(code);
        return code == null || code.isBlank() ? STUDENT : PROMO;
    }
}
