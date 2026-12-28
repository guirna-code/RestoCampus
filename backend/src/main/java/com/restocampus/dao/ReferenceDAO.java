package com.restocampus.dao;

import com.restocampus.model.*;
import org.hibernate.Session;
import java.util.*;

public final class ReferenceDAO {
    private final Session session;
    public ReferenceDAO(Session session) { this.session = session; }

    public <T> GenericDAOImpl<T,Long> of(Class<T> type) { return new GenericDAOImpl<>(session, type); }

    public List<Manager> managers() {
        return session.createQuery("from Manager where actif=true", Manager.class).list();
    }
    public List<Personne> people() { return of(Personne.class).findAll(); }

    public boolean existsAny(Class<? extends Reference> type, Set<String> lowerCaseNames) {
        String entity = session.getMetamodel().entity(type).getName();
        return !session.createQuery("select id from " + entity + " where lower(nom) in :names", Long.class)
                .setParameter("names", lowerCaseNames).setMaxResults(1).list().isEmpty();
    }

    /** Also cache all categories in the current Session for subsequent product inserts. */
    public boolean categoriesExist(Set<Long> categoryIds) {
        return session.createQuery("from Categorie where id in :ids", Categorie.class)
                .setParameter("ids", categoryIds).list().size() == categoryIds.size();
    }
}
