package com.restocampus.dao;

import com.restocampus.model.*;
import com.restocampus.enums.*;
import com.restocampus.exception.CommandeIntrouvableException;
import jakarta.persistence.LockModeType;
import org.hibernate.Session;
import java.time.Instant;
import java.util.*;

public final class CommandeDAO extends GenericDAOImpl<Commande, Long> {
    public CommandeDAO(Session s) { super(s, Commande.class); }
    public Commande locked(long id) {
        return Optional.ofNullable(session.find(Commande.class, id, LockModeType.PESSIMISTIC_WRITE))
                .orElseThrow(CommandeIntrouvableException::new);
    }
    public List<Long> expired(Instant now) {
        return session.createQuery("""
                select c.id from Commande c where c.statut=EN_ATTENTE_PAIEMENT and c.expiration<=:now
                order by c.id
                """, Long.class).setParameter("now", now).setMaxResults(100).list();
    }
    public List<Commande> page(Role role, long user, int page, int size) {
        String scope = switch (role) {
            case CLIENT -> "where c.client.id=:user";
            case CUISINIER -> "where c.cuisinier.id=:user and c.statut in (PAYEE, EN_PREPARATION, PRETE)";
            case CHEF -> "where c.statut in (PAYEE, EN_PREPARATION, PRETE)";
            case MANAGER -> "";
        };
        boolean kitchen = role == Role.CHEF || role == Role.CUISINIER;
        var query = session.createQuery("from Commande c " + scope +
                (kitchen ? " order by c.priorite desc, c.date, c.id" : " order by c.id desc"), Commande.class);
        if (role == Role.CLIENT || role == Role.CUISINIER) query.setParameter("user", user);
        return query.setFirstResult(page * size).setMaxResults(size).list();
    }
    public List<Commande> daily(Instant start, Instant end) {
        return session.createQuery("""
                from Commande c where c.date>=:start and c.date<:end order by c.date
                """, Commande.class).setParameter("start", start).setParameter("end", end).list();
    }
}
