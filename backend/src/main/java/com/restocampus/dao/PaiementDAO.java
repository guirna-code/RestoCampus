package com.restocampus.dao;

import com.restocampus.model.*;
import org.hibernate.Session;
import java.util.*;

public final class PaiementDAO extends GenericDAOImpl<Paiement, Long> {
    public PaiementDAO(Session s) { super(s, Paiement.class); }
    public Optional<Paiement> payment(long order) {
        return session.createQuery("from Paiement where commande.id=:id", Paiement.class)
                .setParameter("id", order).uniqueResultOptional();
    }
    public Optional<Ticket> ticket(long order) {
        return session.createQuery("from Ticket where commande.id=:id", Ticket.class)
                .setParameter("id", order).uniqueResultOptional();
    }
    public Optional<Long> orderForCode(String code) {
        return session.createQuery("select t.commande.id from Ticket t where t.code=:code", Long.class)
                .setParameter("code", code).uniqueResultOptional();
    }
    public List<Paiement> recent() {
        return session.createQuery("from Paiement order by id desc", Paiement.class).setMaxResults(200).list();
    }
}
