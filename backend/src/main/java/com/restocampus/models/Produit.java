package com.restocampus.models;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class Produit extends Reference {
    private BigDecimal prix;
    private boolean disponible = true;
    private Categorie categorie;
    private Recette recette;

    public Produit() {}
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
