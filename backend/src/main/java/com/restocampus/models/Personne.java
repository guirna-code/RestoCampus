package com.restocampus.models;

import com.restocampus.enums.Role;
import java.util.Locale;

public abstract class Personne extends Entite {
    private String nom;
    private String email;
    private String passwordHash;
    private boolean actif = true;

    public Personne() {}
    protected Personne(String nom, String email, String hash) {
        modifier(nom, email);
        passwordHash = hash;
    }
    public abstract Role getRole();
    public String getNom() { return nom; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public boolean isActif() { return actif; }
    public void setActif(boolean value) { actif = value; }
    public void modifier(String nom, String email) {
        this.nom = nom.strip();
        this.email = email.strip().toLowerCase(Locale.ROOT);
    }
}
