package com.restocampus.models;

import com.restocampus.enums.TypeMouvementStock;
import java.math.BigDecimal;
import java.time.Instant;

public class MouvementStock extends Entite {
    private Stock stock;
    private Commande commande;
    private Fournisseur fournisseur;
    private BigDecimal delta;
    private TypeMouvementStock type;
    private Instant date;

    public MouvementStock() {}
    public MouvementStock(Stock stock, BigDecimal delta, TypeMouvementStock type, Commande commande,
                          Fournisseur fournisseur, Instant date) {
        this.stock = stock;
        this.delta = delta;
        this.type = type;
        this.commande = commande;
        this.fournisseur = fournisseur;
        this.date = date;
    }
    public Stock getStock() { return stock; }
    public Commande getCommande() { return commande; }
    public Fournisseur getFournisseur() { return fournisseur; }
    public TypeMouvementStock getType() { return type; }
    public Instant getDate() { return date; }
    public BigDecimal getDelta() { return delta; }
}
