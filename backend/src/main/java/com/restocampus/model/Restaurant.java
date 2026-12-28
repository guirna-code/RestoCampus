package com.restocampus.model;

import jakarta.persistence.*;

@Entity @Table(name="restaurant")
public class Restaurant extends Reference {
    protected Restaurant() {}
    public Restaurant(String nom, String adresse) {
        super(nom);
        this.adresse = adresse;
    }
    @Column(nullable=false) private String adresse;
    public String getAdresse() { return adresse; }
    public void setAdresse(String value) { adresse = value; }
}
