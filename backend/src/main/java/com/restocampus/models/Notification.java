package com.restocampus.models;

import java.time.Instant;

public class Notification extends Entite {
    private Personne personne;
    private String message;
    private Instant date;

    public Notification() {}
    public Notification(Personne personne, String message, Instant date) {
        this.personne = personne;
        this.message = message;
        this.date = date;
    }
    public Personne getPersonne() { return personne; }
    public String getMessage() { return message; }
    public Instant getDate() { return date; }
}
