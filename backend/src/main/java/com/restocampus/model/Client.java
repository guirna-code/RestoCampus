package com.restocampus.model;

import jakarta.persistence.*;
import com.restocampus.enums.Role;

@Entity @DiscriminatorValue("CLIENT")
public class Client extends Personne {
    protected Client() {}
    public Client(String nom, String email, String hash) { super(nom, email, hash); }
    @Override public Role getRole() { return Role.CLIENT; }
}
