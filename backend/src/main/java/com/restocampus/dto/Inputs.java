package com.restocampus.dto;

import com.restocampus.enums.*;
import java.math.BigDecimal;
import java.util.List;

public final class Inputs {
    private Inputs() {}
    public record Credentials(String email, String password) {
        @Override public String toString() { return "Credentials [redacted]"; }
    }
    public record Signup(String nom, String email, String password) {
        @Override public String toString() { return "Signup [redacted]"; }
    }
    public record NewUser(String nom, String email, String password, Role role, boolean distribution) {
        @Override public String toString() { return "NewUser [redacted]"; }
    }
    public record Edit(String nom, String email, Boolean actif, Boolean distribution) {}

    public record ReferenceData(String nom, String detail) {}
    public record ProductData(String nom, BigDecimal prix, long categorieId, Boolean disponible) {}
    public record MenuData(String jour, long restaurantId, List<Long> produitIds) {}
    public record IngredientData(String nom, String unite, BigDecimal quantite, BigDecimal seuil) {}
    public record Movement(long ingredientId, BigDecimal delta, Long fournisseurId) {}
    public record Component(long ingredientId, BigDecimal quantite) {}
    public record RecipeData(String instructions, List<Component> ingredients) {}
    public record Line(long produitId, int quantite) {}
    public record OrderData(long menuId, List<Line> lignes, String promo) {}
    public record Assignment(long cuisinierId, int priorite) {}
    public record Status(StatutCommande statut) {}
    public record Charge(long commandeId, ModePaiement mode) {}
    public record Scan(String code) {}
}
