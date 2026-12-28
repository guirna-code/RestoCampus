package com.restocampus.models;

import com.restocampus.enums.Role;

public class Client extends Personne {
    public Client() {}
    public Client(String nom, String email, String hash) { super(nom, email, hash); }
    @Override public Role getRole() { return Role.CLIENT; }
}
