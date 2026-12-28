package com.restocampus.model;

import jakarta.persistence.*;

@Entity @Table(name="ingredient")
public class Ingredient extends Reference {
    protected Ingredient() {}
    public Ingredient(String nom, String unite) {
        super(nom);
        this.unite = unite;
    }
    @Column(nullable=false) private String unite;
    public String getUnite() { return unite; }
}
