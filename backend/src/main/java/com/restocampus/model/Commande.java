package com.restocampus.model;

import jakarta.persistence.*;
import com.restocampus.enums.StatutCommande;
import java.math.*;
import java.time.*;
import java.util.*;
import static com.restocampus.enums.StatutCommande.*;

@Entity @Table(name="commande")
public class Commande extends Entite {
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="client_id")
    private Client client;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="restaurant_id")
    private Restaurant restaurant;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="cuisinier_id")
    private Cuisinier cuisinier;
    @OneToMany(mappedBy="commande", cascade=CascadeType.ALL, orphanRemoval=true)
    private List<LigneCommande> lignes = new ArrayList<>();
    @Enumerated(EnumType.STRING) private StatutCommande statut = CREEE;
    @Column(name="created_at") private Instant date;
    private Instant expiration;
    @Column(precision=12, scale=2) private BigDecimal total = BigDecimal.ZERO;
    private int priorite;
    private boolean validee;

    protected Commande() {}
    public Commande(Client client, Restaurant restaurant, Instant date) {
        this.client = client;
        this.restaurant = restaurant;
        this.date = date;
        expiration = date.plus(Duration.ofMinutes(15));
    }
    private void exiger(StatutCommande attendu) {
        if (statut != attendu) throw new IllegalStateException("Transition interdite");
    }
    public void ajouter(Produit produit) { ajouter(produit, 1); }
    public void ajouter(Produit produit, int quantite) {
        exiger(CREEE);
        if (!produit.isDisponible() || quantite < 1 || quantite > 100)
            throw new IllegalArgumentException("Ligne invalide");
        var ligne = new LigneCommande(this, produit, quantite);
        lignes.add(ligne);
        total = total.add(ligne.sousTotal());
    }
    public void confirmer(BigDecimal remise) {
        exiger(CREEE);
        if (remise.signum() < 0 || remise.compareTo(total) >= 0)
            throw new IllegalArgumentException("Total invalide");
        total = total.subtract(remise).setScale(2, RoundingMode.HALF_UP);
        if (total.signum() <= 0) throw new IllegalArgumentException("Total nul");
        statut = EN_ATTENTE_PAIEMENT;
    }
    public void payer(Instant now) {
        exiger(EN_ATTENTE_PAIEMENT);
        if (!now.isBefore(expiration)) throw new IllegalStateException("Commande expirée");
        statut = PAYEE;
    }
    public void annuler() { exiger(EN_ATTENTE_PAIEMENT); statut = ANNULEE; }
    public void affecter(Cuisinier cook, int priorite) {
        exiger(PAYEE);
        if (!cook.isActif() || priorite < 0 || priorite > 9) throw new IllegalArgumentException("Affectation invalide");
        this.cuisinier = cook;
        this.priorite = priorite;
    }
    public void commencer() {
        exiger(PAYEE);
        if (cuisinier == null) throw new IllegalStateException("Affectation requise");
        statut = EN_PREPARATION;
    }
    public void terminer() { exiger(EN_PREPARATION); statut = PRETE; }
    public void valider() {
        exiger(PRETE);
        if (validee) throw new IllegalStateException("Déjà validée");
        validee = true;
    }
    public void retirer() {
        exiger(PRETE);
        if (!validee) throw new IllegalStateException("Validation du chef requise");
        statut = RETIREE;
    }
    public Client getClient() { return client; }
    public Restaurant getRestaurant() { return restaurant; }
    public Cuisinier getCuisinier() { return cuisinier; }
    public List<LigneCommande> getLignes() { return Collections.unmodifiableList(lignes); }
    public StatutCommande getStatut() { return statut; }
    public Instant getDate() { return date; }
    public Instant getExpiration() { return expiration; }
    public BigDecimal getTotal() { return total; }
    public int getPriorite() { return priorite; }
    public boolean isValidee() { return validee; }
}
