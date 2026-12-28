package com.restocampus.models;

import com.restocampus.enums.Role;

public class Chef extends Personne {
    public Chef() {}
    public Chef(String nom, String email, String hash) { super(nom, email, hash); }
    @Override public Role getRole() { return Role.CHEF; }
}
