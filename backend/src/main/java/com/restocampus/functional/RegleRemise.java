package com.restocampus.functional;

import com.restocampus.model.Commande;
import java.math.BigDecimal;

@FunctionalInterface
public interface RegleRemise {
    BigDecimal calculer(Commande commande);
}
