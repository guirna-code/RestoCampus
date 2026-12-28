package com.restocampus.model;

import jakarta.persistence.*;
import com.restocampus.enums.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity @Table(name="paiement")
public class Paiement extends Entite {
    @OneToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="commande_id", unique=true)
    private Commande commande;
    @Column(precision=12, scale=2) private BigDecimal montant;
    @Enumerated(EnumType.STRING) private ModePaiement mode;
    @Enumerated(EnumType.STRING) private StatutPaiement statut;
    @Column(name="paid_at") private Instant date;
    @Column(unique=true) private String reference;

    protected Paiement() {}
    public Paiement(Commande commande, ModePaiement mode, Instant date, String reference) {
        this.commande = commande;
        this.montant = commande.getTotal();
        this.mode = mode;
        this.statut = StatutPaiement.ACCEPTE;
        this.date = date;
        this.reference = reference;
    }
    public Commande getCommande() { return commande; }
    public BigDecimal getMontant() { return montant; }
    public ModePaiement getMode() { return mode; }
    public StatutPaiement getStatut() { return statut; }
    public Instant getDate() { return date; }
    public String getReference() { return reference; }
}
