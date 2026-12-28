package com.restocampus.strategy;

import com.restocampus.model.Commande;
import java.math.BigDecimal;

/** Simulated Application approval up to 500 MAD per order. */
public final class PaiementApplication implements PaymentStrategy {
    @Override public PaymentResult pay(Commande commande) {
        return PaymentResult.simulate("APPLICATION", commande.getTotal().signum() > 0
                && commande.getTotal().compareTo(BigDecimal.valueOf(500)) <= 0);
    }
}
