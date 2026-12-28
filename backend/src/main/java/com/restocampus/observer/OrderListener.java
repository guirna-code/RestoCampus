package com.restocampus.observer;

import com.restocampus.model.Commande;
import org.hibernate.Session;

@FunctionalInterface
public interface OrderListener {
    void onChange(Session session, Commande commande);
}
