package com.restocampus.dao;

import org.hibernate.Session;
import jakarta.persistence.TypedQuery;
import java.util.*;

public class GenericDAOImpl<T, ID> implements GenericDAO<T, ID> {
    protected final Session session;
    private final Class<T> type;
    public GenericDAOImpl(Session session, Class<T> type) {
        this.session = session;
        this.type = type;
    }
    public T save(T entity) { session.persist(entity); return entity; }
    public T update(T entity) { return session.merge(entity); }
    public Optional<T> findById(ID id) { return Optional.ofNullable(session.find(type, id)); }
    public T require(ID id) { return findById(id).orElseThrow(NoSuchElementException::new); }
    public List<T> findAll() {
        String name = session.getMetamodel().entity(type).getName();
        TypedQuery<T> query = session.createQuery("from " + name + " order by id", type);
        return query.getResultList();
    }
    public void delete(ID id) { session.remove(require(id)); }
}
