package com.restocampus.observer;

import com.restocampus.model.*;
import org.hibernate.Session;
import java.time.Clock;
import java.util.List;

public final class OrderEvents implements OrderListener {
    private final List<OrderListener> listeners;

    public OrderEvents(List<OrderListener> listeners) { this.listeners = List.copyOf(listeners); }

    @Override public void onChange(Session s, Commande order) {
        listeners.forEach(listener -> listener.onChange(s, order));
    }

    public static OrderListener inbox(Clock clock) {
        return (s, c) -> {
            String message = "Commande #" + c.getId() + " • " + c.getStatut();
            if (c.getStatut() == com.restocampus.enums.StatutCommande.PRETE && c.isValidee())
                message += " • Retrait autorisé";
            s.persist(new Notification(c.getClient(), message, clock.instant()));
        };
    }
}
