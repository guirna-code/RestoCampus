package com.restocampus.models;

public class Ingredient extends Reference {
    public Ingredient() {}
    public Ingredient(String nom, String unite) {
        super(nom);
        this.unite = unite;
    }
    private String unite;
    public String getUnite() { return unite; }
}
