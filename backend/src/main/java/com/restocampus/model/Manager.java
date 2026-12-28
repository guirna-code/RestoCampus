package com.restocampus.model;

import jakarta.persistence.*;
import com.restocampus.enums.Role;

@Entity @DiscriminatorValue("MANAGER")
public class Manager extends Personne {
    protected Manager() {}
    public Manager(String nom, String email, String hash) { super(nom, email, hash); }
    @Override public Role getRole() { return Role.MANAGER; }
}
