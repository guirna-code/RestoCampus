package com.restocampus.model;

import jakarta.persistence.*;

@Entity @Table(name="fournisseur")
public class Fournisseur extends Reference {
    protected Fournisseur() {}
    public Fournisseur(String nom, String contact) {
        super(nom);
        this.contact = contact;
    }
    @Column(nullable=false) private String contact;
    public String getContact() { return contact; }
    public void setContact(String value) { contact = value; }
}
