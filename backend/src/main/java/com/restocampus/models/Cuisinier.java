package com.restocampus.models;

import com.restocampus.enums.Role;

public class Cuisinier extends Personne {
    public Cuisinier() {}
    public Cuisinier(String nom, String email, String hash) { super(nom, email, hash); }
    @Override public Role getRole() { return Role.CUISINIER; }
    private boolean distribution;
    public boolean isDistribution() { return distribution; }
    public void setDistribution(boolean value) { distribution = value; }
}
