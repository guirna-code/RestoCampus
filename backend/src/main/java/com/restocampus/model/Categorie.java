package com.restocampus.model;

import jakarta.persistence.*;

@Entity @Table(name="categorie")
public class Categorie extends Reference {
    protected Categorie() {}
    public Categorie(String nom) {
        super(nom);
    }
}
