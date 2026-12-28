package com.restocampus.models;

import java.util.*;
import java.math.BigDecimal;

public class Recette extends Entite {
    private String instructions;
    private List<LigneRecette> lignes = new ArrayList<>();
    public Recette() {}
    public Recette(String instructions) { this.instructions = instructions; }
    public void ajouter(Ingredient ingredient, BigDecimal quantite) {
        if (quantite.signum() <= 0 || lignes.stream().anyMatch(l -> l.getIngredient().equals(ingredient)))
            throw new IllegalArgumentException("Ingrédient invalide ou répété");
        lignes.add(new LigneRecette(this, ingredient, quantite));
    }
    public String getInstructions() { return instructions; }
    public List<LigneRecette> getLignes() { return Collections.unmodifiableList(lignes); }
}
