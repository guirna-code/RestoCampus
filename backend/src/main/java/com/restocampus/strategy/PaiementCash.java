package com.restocampus.strategy;

import com.restocampus.model.Commande;
import java.math.BigDecimal;

/** Simulated Cash approval up to 1000 MAD per order. */
public final class PaiementCash implements PaymentStrategy {
    @Override public PaymentResult pay(Commande commande) {
        return PaymentResult.simulate("CASH", commande.getTotal().signum() > 0
                && commande.getTotal().compareTo(BigDecimal.valueOf(1000)) <= 0);
    }
}
