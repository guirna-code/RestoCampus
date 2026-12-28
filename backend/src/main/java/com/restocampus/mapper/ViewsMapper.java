package com.restocampus.mapper;

import com.restocampus.model.*;
import com.restocampus.dto.Views.*;

public final class ViewsMapper {
    private ViewsMapper() {}
    public static User user(Personne p) {
        return new User(p.getId(), p.getNom(), p.getEmail(), p.getRole(), p.isActif(),
                p instanceof Cuisinier c && c.isDistribution());
    }
    public static Product product(Produit p) {
        return new Product(p.getId(), p.getNom(), p.getPrix(), p.isDisponible(),
                p.getCategorie().getId(), p.getCategorie().getNom());
    }
    public static Supply supply(Stock s) {
        Ingredient i = s.getIngredient();
        return new Supply(i.getId(), i.getNom(), i.getUnite(), s.getQuantite(), s.getSeuil(), s.isBas());
    }
    public static Recipe recipe(Recette r) {
        return new Recipe(r.getInstructions(), r.getLignes().stream().map(l -> {
            Ingredient i = l.getIngredient();
            return new Part(i.getId(), i.getNom(), i.getUnite(), l.getQuantite());
        }).toList());
    }
    public static Order order(Commande c) {
        return new Order(c.getId(), c.getClient().getId(), c.getRestaurant().getId(),
                c.getCuisinier() == null ? null : c.getCuisinier().getId(), c.getStatut(),
                c.getDate().toString(), c.getExpiration().toString(), c.getPriorite(), c.isValidee(), c.getTotal(),
                c.getLignes().stream().map(l -> new Item(l.getProduit().getId(), l.getNom(),
                        l.getPrix(), l.getQuantite())).toList());
    }
    public static Payment payment(Paiement p) {
        return new Payment(p.getId(), p.getCommande().getId(), p.getMontant(), p.getMode(), p.getStatut(),
                p.getDate().toString(), p.getReference());
    }
}
