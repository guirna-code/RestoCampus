package com.restocampus.model;

import jakarta.persistence.*;
import com.restocampus.enums.Role;

@Entity @DiscriminatorValue("CUISINIER")
public class Cuisinier extends Personne {
    protected Cuisinier() {}
    public Cuisinier(String nom, String email, String hash) { super(nom, email, hash); }
    @Override public Role getRole() { return Role.CUISINIER; }
    private boolean distribution;
    public boolean isDistribution() { return distribution; }
    public void setDistribution(boolean value) { distribution = value; }
}
