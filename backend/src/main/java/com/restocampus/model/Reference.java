package com.restocampus.model;

import jakarta.persistence.*;

@MappedSuperclass
public abstract class Reference extends Entite {
    @Column(nullable=false, unique=true) private String nom;
    protected Reference() {}
    protected Reference(String nom) { renommer(nom); }
    public String getNom() { return nom; }
    public void renommer(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Nom obligatoire");
        nom = value.strip();
    }
}
