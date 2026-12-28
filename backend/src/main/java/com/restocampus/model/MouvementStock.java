package com.restocampus.model;

import jakarta.persistence.*;
import com.restocampus.enums.TypeMouvementStock;
import java.math.BigDecimal;
import java.time.Instant;

@Entity @Table(name="mouvement_stock")
public class MouvementStock extends Entite {
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="stock_id")
    private Stock stock;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="commande_id")
    private Commande commande;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="fournisseur_id")
    private Fournisseur fournisseur;
    @Column(precision=15, scale=3) private BigDecimal delta;
    @Enumerated(EnumType.STRING) private TypeMouvementStock type;
    @Column(name="created_at") private Instant date;

    protected MouvementStock() {}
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
    public BigDecimal getDelta() { return delta; }
}
