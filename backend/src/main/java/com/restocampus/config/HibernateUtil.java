package com.restocampus.config;

import com.restocampus.model.*;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;

public final class HibernateUtil {
    private static SessionFactory factory;
    private static Settings.Database configured;

    private HibernateUtil() {}

    public static synchronized SessionFactory start(Settings.Database db) {
        if (factory != null && factory.isOpen()) {
            if (!configured.equals(db)) throw new IllegalStateException("Another database is active");
            return factory;
        }
        Configuration cfg = new Configuration().configure()
                .setProperty("hibernate.connection.url", db.url())
                .setProperty("hibernate.connection.username", db.user())
                .setProperty("hibernate.connection.password", db.password());
        for (Class<?> entity : new Class<?>[] {
                Personne.class, Client.class, Manager.class, Chef.class, Cuisinier.class,
                Restaurant.class, Menu.class, Produit.class, Categorie.class, Commande.class,
                LigneCommande.class, Paiement.class, Ticket.class, Ingredient.class, Recette.class,
                LigneRecette.class, Stock.class, MouvementStock.class, Fournisseur.class, Notification.class
        }) cfg.addAnnotatedClass(entity);
        factory = cfg.buildSessionFactory();
        configured = db;
        return factory;
    }

    public static synchronized void shutdown() {
        if (factory != null) factory.close();
        factory = null;
        configured = null;
    }
}
