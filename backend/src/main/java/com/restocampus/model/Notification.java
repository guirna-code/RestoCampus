package com.restocampus.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="notification")
public class Notification extends Entite {
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="personne_id")
    private Personne personne;
    private String message;
    @Column(name="created_at") private Instant date;

    protected Notification() {}
    public Notification(Personne personne, String message, Instant date) {
        this.personne = personne;
        this.message = message;
        this.date = date;
    }
    public String getMessage() { return message; }
    public Instant getDate() { return date; }
}
