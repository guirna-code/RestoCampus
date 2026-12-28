package com.restocampus.model;

import jakarta.persistence.*;
import java.util.*;
import java.math.BigDecimal;

@Entity @Table(name="recette")
public class Recette extends Entite {
    @Column(nullable=false, length=2000) private String instructions;
    @OneToMany(mappedBy="recette", cascade=CascadeType.ALL, orphanRemoval=true)
    private List<LigneRecette> lignes = new ArrayList<>();
    protected Recette() {}
    public Recette(String instructions) { this.instructions = instructions; }
    public void ajouter(Ingredient ingredient, BigDecimal quantite) {
        if (quantite.signum() <= 0 || lignes.stream().anyMatch(l -> l.getIngredient().equals(ingredient)))
            throw new IllegalArgumentException("Ingrédient invalide ou répété");
        lignes.add(new LigneRecette(this, ingredient, quantite));
    }
    public String getInstructions() { return instructions; }
    public List<LigneRecette> getLignes() { return Collections.unmodifiableList(lignes); }
}
