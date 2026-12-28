package com.restocampus.strategy;

import com.restocampus.model.Commande;

public interface PaymentStrategy {
    PaymentResult pay(Commande commande);
}
