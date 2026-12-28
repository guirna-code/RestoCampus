package com.restocampus.factory;

import com.restocampus.enums.ModePaiement;
import com.restocampus.strategy.*;

public final class PaymentFactory {
    public PaymentStrategy create(ModePaiement mode) {
        return switch (mode) {
            case APPLICATION -> new PaiementApplication();
            case TPE -> new PaiementTPE();
            case CASH -> new PaiementCash();
        };
    }
}
