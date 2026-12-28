package com.restocampus.models;

import java.math.BigDecimal;

public class LigneRecette extends Entite {
    private Recette recette;
    private Ingredient ingredient;
    private BigDecimal quantite;

    public LigneRecette() {}
    LigneRecette(Recette recette, Ingredient ingredient, BigDecimal quantite) {
        this.recette = recette;
        this.ingredient = ingredient;
        this.quantite = quantite;
    }
    public Ingredient getIngredient() { return ingredient; }
    public BigDecimal getQuantite() { return quantite; }
}
