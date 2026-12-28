package com.restocampus.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Entity @Table(name="produit")
public class Produit extends Reference {
    @Column(precision=12, scale=2, nullable=false) private BigDecimal prix;
    private boolean disponible = true;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="categorie_id")
    private Categorie categorie;
    @OneToOne(fetch=FetchType.LAZY, cascade=CascadeType.ALL, orphanRemoval=true)
    @JoinColumn(name="recette_id", unique=true)
    private Recette recette;

    protected Produit() {}
    public Produit(String nom, BigDecimal prix, Categorie categorie) {
        modifier(nom, prix, categorie, true);
    }
    public void modifier(String nom, BigDecimal prix, Categorie categorie, boolean disponible) {
        renommer(nom);
        if (prix.signum() <= 0) throw new IllegalArgumentException("Prix invalide");
        this.prix = prix.setScale(2, RoundingMode.UNNECESSARY);
        this.categorie = categorie;
        this.disponible = disponible;
    }
    public BigDecimal getPrix() { return prix; }
    public boolean isDisponible() { return disponible; }
    public void retirer() { disponible = false; }
    public Categorie getCategorie() { return categorie; }
    public Recette getRecette() { return recette; }
    public void setRecette(Recette recette) { this.recette = recette; }
}
