package com.restocampus.models;

import com.restocampus.enums.StatutTicket;
import java.time.Instant;

public class Ticket extends Entite {
    private final Commande commande;
    private final String code;
    private final Instant expiration;
    private StatutTicket statut;

    public Ticket(Commande commande, String code, Instant expiration) {
        this(commande, code, expiration, StatutTicket.VALIDE);
    }

    public Ticket(Commande commande, String code, Instant expiration, StatutTicket statut) {
        this.commande = commande;
        this.code = code;
        this.expiration = expiration;
        this.statut = statut;
    }

    public StatutTicket statut(Instant now) {
        if (statut == StatutTicket.VALIDE && !now.isBefore(expiration)) {
            return StatutTicket.EXPIRE;
        }
        return statut;
    }

    public void utiliser(Instant now) {
        if (statut(now) != StatutTicket.VALIDE) throw new IllegalStateException("Ticket non valide");
        commande.retirer();
        statut = StatutTicket.UTILISE;
    }

    public StatutTicket getStatut() { return statut; }
    public String getCode() { return code; }
    public Instant getExpiration() { return expiration; }
    public Commande getCommande() { return commande; }
}
