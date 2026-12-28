package com.restocampus.strategy;

import com.restocampus.model.Commande;
import java.math.BigDecimal;

/** Simulated TPE approval up to 2000 MAD per order. */
public final class PaiementTPE implements PaymentStrategy {
    @Override public PaymentResult pay(Commande commande) {
        return PaymentResult.simulate("TPE", commande.getTotal().signum() > 0
                && commande.getTotal().compareTo(BigDecimal.valueOf(2000)) <= 0);
    }
}
