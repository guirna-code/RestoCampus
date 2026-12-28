package com.restocampus.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity @Table(name="ligne_commande")
public class LigneCommande extends Entite {
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="commande_id")
    private Commande commande;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="produit_id")
    private Produit produit;
    @Embedded private PurchasedProduct purchase;
    private int quantite;

    protected LigneCommande() {}
    LigneCommande(Commande commande, Produit produit, int quantite) {
        this.commande = commande;
        this.produit = produit;
        this.purchase = new PurchasedProduct(produit.getNom(), produit.getPrix());
        this.quantite = quantite;
    }
    public Produit getProduit() { return produit; }
    public String getNom() { return purchase.nom(); }
    public BigDecimal getPrix() { return purchase.prix(); }
    public int getQuantite() { return quantite; }
    public BigDecimal sousTotal() { return getPrix().multiply(BigDecimal.valueOf(quantite)); }
}
