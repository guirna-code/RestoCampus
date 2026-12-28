package com.restocampus.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity @Table(name="stock")
public class Stock extends Entite {
    @OneToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="ingredient_id", unique=true)
    private Ingredient ingredient;
    @Column(precision=15, scale=3) private BigDecimal quantite;
    @Column(precision=15, scale=3) private BigDecimal seuil;

    protected Stock() {}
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
