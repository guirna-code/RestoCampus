package com.restocampus.model;

import jakarta.persistence.*;
import com.restocampus.enums.StatutTicket;
import java.time.Instant;

@Entity @Table(name="ticket")
public class Ticket extends Entite {
    @OneToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="commande_id", unique=true)
    private Commande commande;
    @Column(unique=true, nullable=false) private String code;
    @Enumerated(EnumType.STRING) private StatutTicket statut = StatutTicket.VALIDE;
    private Instant expiration;

    protected Ticket() {}
    public Ticket(Commande commande, String code, Instant expiration) {
        this.commande = commande;
        this.code = code;
        this.expiration = expiration;
    }
    public StatutTicket statut(Instant now) {
        return statut == StatutTicket.VALIDE && !now.isBefore(expiration) ? StatutTicket.EXPIRE : statut;
    }
    public void utiliser(Instant now) {
        if (statut(now) != StatutTicket.VALIDE) throw new IllegalStateException("Ticket non valide");
        commande.retirer();
        statut = StatutTicket.UTILISE;
    }
    public String getCode() { return code; }
    public Instant getExpiration() { return expiration; }
    public Commande getCommande() { return commande; }
}
