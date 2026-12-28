package com.restocampus.interfaces;

import com.restocampus.models.Commande;
import java.math.BigDecimal;

@FunctionalInterface
public interface RegleRemise {
    BigDecimal calculer(Commande commande);
}
