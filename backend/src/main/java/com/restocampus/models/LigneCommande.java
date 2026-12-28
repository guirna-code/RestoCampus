package com.restocampus.models;

import java.math.BigDecimal;

public class LigneCommande extends Entite {
    private final Produit produit;
    // Le reçu garde le nom et le prix au moment de l'achat.
    private final String nom;
    private final BigDecimal prix;
    private final int quantite;

    public LigneCommande(Produit produit, String nom, BigDecimal prix, int quantite) {
        this.produit = produit;
        this.nom = nom;
        this.prix = prix;
        this.quantite = quantite;
    }

    public Produit getProduit() { return produit; }
    public String getNom() { return nom; }
    public BigDecimal getPrix() { return prix; }
    public int getQuantite() { return quantite; }

    public BigDecimal sousTotal() {
        return prix.multiply(BigDecimal.valueOf(quantite));
    }
}
