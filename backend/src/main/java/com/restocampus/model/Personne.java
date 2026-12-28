package com.restocampus.model;

import jakarta.persistence.*;
import com.restocampus.enums.Role;
import java.util.Locale;

@Entity @Table(name="personne")
@Inheritance(strategy=InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name="role")
public abstract class Personne extends Entite {
    @Column(nullable=false) private String nom;
    @Column(nullable=false, unique=true) private String email;
    @Column(name="password_hash", nullable=false) private String passwordHash;
    private boolean actif = true;

    protected Personne() {}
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
