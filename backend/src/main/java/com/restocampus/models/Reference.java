package com.restocampus.models;

public abstract class Reference extends Entite {
    private String nom;
    public Reference() {}
    protected Reference(String nom) { renommer(nom); }
    public String getNom() { return nom; }
    public void renommer(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Nom obligatoire");
        nom = value.strip();
    }
}
