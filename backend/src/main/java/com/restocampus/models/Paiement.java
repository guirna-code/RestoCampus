package com.restocampus.models;

import com.restocampus.enums.ModePaiement;
import com.restocampus.enums.StatutPaiement;
import java.math.BigDecimal;
import java.time.Instant;

public class Paiement extends Entite {
    private final Commande commande;
    private final BigDecimal montant;
    private final ModePaiement mode;
    private final StatutPaiement statut;
    private final Instant date;
    private final String reference;

    public Paiement(Commande commande, ModePaiement mode, Instant date, String reference) {
        this(commande, mode, date, reference, commande.getTotal(), StatutPaiement.ACCEPTE);
    }

    public Paiement(Commande commande, ModePaiement mode, Instant date, String reference,
                    BigDecimal montant, StatutPaiement statut) {
        this.commande = commande;
        this.montant = montant;
        this.mode = mode;
        this.statut = statut;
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
