package com.restocampus.dto;

import com.restocampus.enums.*;
import java.math.BigDecimal;
import java.util.List;

public final class Inputs {
    private Inputs() {}
    public record ReferenceData(String nom, String detail) {}
    public record ProductData(String nom, BigDecimal prix, long categorieId, Boolean disponible) {}
    public record MenuData(String jour, long restaurantId, List<Long> produitIds) {}
    public record IngredientData(String nom, String unite, BigDecimal quantite, BigDecimal seuil) {}
    public record Movement(long ingredientId, BigDecimal delta, Long fournisseurId) {}
    public record Component(long ingredientId, BigDecimal quantite) {}
    public record RecipeData(String instructions, List<Component> ingredients) {}
    public record Line(long produitId, int quantite) {}
    public record OrderData(long menuId, List<Line> lignes, String promo) {
        public static class Builder {
            private final long menuId;
            private final List<Line> lines = new java.util.ArrayList<>();
            private String promo;
            public Builder(long menuId) { this.menuId = menuId; }
            public Builder add(long productId, int count) { lines.add(new Line(productId, count)); return this; }
            public Builder promo(String code) { promo = code; return this; }
            public OrderData build() { return new OrderData(menuId, List.copyOf(lines), promo); }
        }
    }
    public record Assignment(long cuisinierId, int priorite) {}
    public record Status(StatutCommande statut) {}
    public record Charge(long commandeId, ModePaiement mode) {}
    public record Scan(String code) {}
}
