package com.restocampus.model;

import jakarta.persistence.*;
import com.restocampus.enums.Role;

@Entity @DiscriminatorValue("CHEF")
public class Chef extends Personne {
    protected Chef() {}
    public Chef(String nom, String email, String hash) { super(nom, email, hash); }
    @Override public Role getRole() { return Role.CHEF; }
}
