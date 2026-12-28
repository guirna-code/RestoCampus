package com.restocampus.dao;

import com.restocampus.model.*;
import org.hibernate.Session;
import java.util.*;

public final class ClientDAO extends GenericDAOImpl<Client, Long> {
    public ClientDAO(Session s) { super(s, Client.class); }
    public Optional<Personne> byEmail(String email) {
        return session.createQuery("from Personne where email = :email", Personne.class)
                .setParameter("email", email).uniqueResultOptional();
    }
    public List<Notification> notifications(long id) {
        return session.createQuery("from Notification where personne.id=:id order by id desc", Notification.class)
                .setParameter("id", id).setMaxResults(100).list();
    }
    public List<Cuisinier> cooks() {
        return session.createQuery("from Cuisinier where actif=true order by nom", Cuisinier.class).list();
    }
}
