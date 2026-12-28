package com.restocampus.models;

import com.restocampus.enums.Role;

public class Manager extends Personne {
    public Manager() {}
    public Manager(String nom, String email, String hash) { super(nom, email, hash); }
    @Override public Role getRole() { return Role.MANAGER; }
}
