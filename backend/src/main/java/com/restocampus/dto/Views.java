package com.restocampus.dto;

import java.math.BigDecimal;
import java.util.List;
import com.restocampus.enums.*;

public final class Views {
    private Views() {}
    public record User(long id, String nom, String email, Role role, boolean actif, boolean distribution) {}
    public record Ref(long id, String nom, String detail) {}
    public record Product(long id, String nom, BigDecimal prix, boolean disponible, long categorieId, String categorie) {}
    public record DailyMenu(long id, String jour, long restaurantId, String restaurant, List<Product> produits) {}
    public record Supply(long ingredientId, String nom, String unite, BigDecimal quantite, BigDecimal seuil, boolean bas) {}
    public record Part(long ingredientId, String nom, String unite, BigDecimal quantite) {}
    public record Recipe(String instructions, List<Part> ingredients) {}
    public record Item(long produitId, String nom, BigDecimal prix, int quantite) {}
    public record Order(long id, long clientId, long restaurantId, Long cuisinierId, StatutCommande statut,
                        String date, String expiration, int priorite, boolean validee, BigDecimal total,
                        List<Item> lignes) {}
    public record Payment(long id, long commandeId, BigDecimal montant, ModePaiement mode, StatutPaiement statut,
                          String date, String reference) {}
    public record Pass(long commandeId, String code, String expiration, StatutTicket statut) {}
    public record Notice(long id, String message, String date) {}
}
