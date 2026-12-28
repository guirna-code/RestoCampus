package com.restocampus.models;

public class Restaurant extends Reference {
    public Restaurant() {}
    public Restaurant(String nom, String adresse) {
        super(nom);
        this.adresse = adresse;
    }
    private String adresse;
    public String getAdresse() { return adresse; }
    public void setAdresse(String value) { adresse = value; }
}
