package com.restocampus.models;

public class Fournisseur extends Reference {
    public Fournisseur() {}
    public Fournisseur(String nom, String contact) {
        super(nom);
        this.contact = contact;
    }
    private String contact;
    public String getContact() { return contact; }
    public void setContact(String value) { contact = value; }
}
