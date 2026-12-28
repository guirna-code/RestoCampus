package com.restocampus.services;

import com.restocampus.exceptions.ValidationException;
import com.restocampus.interfaces.RegleRemise;
import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Discounts {
    private Discounts() {}

    public static RegleRemise forCode(String code) {
        // Le code promo remplace la remise étudiant habituelle.
        BigDecimal rate;
        if (code == null || code.isBlank()) {
            rate = new BigDecimal("0.05");
        } else if ("CAMPUS10".equalsIgnoreCase(code)) {
            rate = new BigDecimal("0.10");
        } else {
            throw new ValidationException();
        }
        return order -> order.getTotal().multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }
}
