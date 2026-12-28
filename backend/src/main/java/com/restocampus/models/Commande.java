package com.restocampus.models;

import com.restocampus.enums.StatutCommande;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static com.restocampus.enums.StatutCommande.*;

public class Commande extends Entite {
    private final Client client;
    private final Restaurant restaurant;
    private Cuisinier cuisinier;
    private final List<LigneCommande> lignes = new ArrayList<>();
    private StatutCommande statut;
    private final Instant date;
    private final Instant expiration;
    private BigDecimal total;
    private int priorite;
    private boolean validee;

    public Commande(Client client, Restaurant restaurant, Instant date) {
        this(client, restaurant, date, date.plus(Duration.ofMinutes(15)), BigDecimal.ZERO, CREEE, null, 0, false);
    }

    // Pour une commande existante, on conserve le montant et l'échéance de l'achat.
    public Commande(Client client, Restaurant restaurant, Instant date, Instant expiration,
                    BigDecimal total, StatutCommande statut, Cuisinier cuisinier, int priorite, boolean validee) {
        this.client = client;
        this.restaurant = restaurant;
        this.date = date;
        this.expiration = expiration;
        this.total = total;
        this.statut = statut;
        this.cuisinier = cuisinier;
        this.priorite = priorite;
        this.validee = validee;
    }

    public void ajouterLigneEnregistree(LigneCommande ligne) {
        // Le total enregistré inclut déjà la remise.
        lignes.add(ligne);
    }

    private void exiger(StatutCommande attendu) {
        if (statut != attendu) {
            throw new IllegalStateException("Transition interdite");
        }
    }

    public void ajouter(Produit produit) { ajouter(produit, 1); }

    public void ajouter(Produit produit, int quantite) {
        exiger(CREEE);
        if (!produit.isDisponible() || quantite < 1 || quantite > 100) {
            throw new IllegalArgumentException("Ligne invalide");
        }
        LigneCommande ligne = new LigneCommande(produit, produit.getNom(), produit.getPrix(), quantite);
        lignes.add(ligne);
        total = total.add(ligne.sousTotal());
    }

    public void confirmer(BigDecimal remise) {
        exiger(CREEE);
        if (remise.signum() < 0 || remise.compareTo(total) >= 0) {
            throw new IllegalArgumentException("Total invalide");
        }
        total = total.subtract(remise).setScale(2, RoundingMode.HALF_UP);
        if (total.signum() <= 0) throw new IllegalArgumentException("Total nul");
        statut = EN_ATTENTE_PAIEMENT;
    }

    public void payer(Instant now) {
        exiger(EN_ATTENTE_PAIEMENT);
        if (!now.isBefore(expiration)) throw new IllegalStateException("Commande expirée");
        statut = PAYEE;
    }

    public void annuler() {
        exiger(EN_ATTENTE_PAIEMENT);
        statut = ANNULEE;
    }

    public void affecter(Cuisinier cuisinier, int priorite) {
        exiger(PAYEE);
        if (!cuisinier.isActif() || priorite < 0 || priorite > 9) {
            throw new IllegalArgumentException("Affectation invalide");
        }
        this.cuisinier = cuisinier;
        this.priorite = priorite;
    }

    public void commencer() {
        exiger(PAYEE);
        if (cuisinier == null) throw new IllegalStateException("Affectation requise");
        statut = EN_PREPARATION;
    }

    public void terminer() {
        exiger(EN_PREPARATION);
        statut = PRETE;
    }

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
