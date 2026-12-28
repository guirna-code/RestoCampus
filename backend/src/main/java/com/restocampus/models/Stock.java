package com.restocampus.models;

import java.math.BigDecimal;

public class Stock extends Entite {
    private Ingredient ingredient;
    private BigDecimal quantite;
    private BigDecimal seuil;

    public Stock() {}
    public Stock(Ingredient ingredient, BigDecimal quantite, BigDecimal seuil) {
        this.ingredient = ingredient;
        if (quantite.signum() < 0) throw new IllegalArgumentException("Quantité négative");
        this.quantite = quantite;
        setSeuil(seuil);
    }
    public void setSeuil(BigDecimal seuil) {
        if (seuil.signum() < 0) throw new IllegalArgumentException("Seuil négatif");
        this.seuil = seuil;
    }
    public void mouvement(BigDecimal delta) {
        BigDecimal apres = quantite.add(delta);
        if (apres.signum() < 0) throw new IllegalStateException("Stock insuffisant");
        quantite = apres;
    }
    public boolean isBas() { return quantite.compareTo(seuil) <= 0; }
    public Ingredient getIngredient() { return ingredient; }
    public BigDecimal getQuantite() { return quantite; }
    public BigDecimal getSeuil() { return seuil; }
}
