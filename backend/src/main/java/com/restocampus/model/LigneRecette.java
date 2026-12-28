package com.restocampus.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity @Table(name="ligne_recette")
public class LigneRecette extends Entite {
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="recette_id")
    private Recette recette;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="ingredient_id")
    private Ingredient ingredient;
    @Column(precision=15, scale=3) private BigDecimal quantite;

    protected LigneRecette() {}
    LigneRecette(Recette recette, Ingredient ingredient, BigDecimal quantite) {
        this.recette = recette;
        this.ingredient = ingredient;
        this.quantite = quantite;
    }
    public Ingredient getIngredient() { return ingredient; }
    public BigDecimal getQuantite() { return quantite; }
}
