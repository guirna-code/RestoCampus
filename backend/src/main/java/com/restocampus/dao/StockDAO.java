package com.restocampus.dao;

import com.restocampus.model.*;
import jakarta.persistence.LockModeType;
import org.hibernate.Session;
import java.util.*;

public final class StockDAO extends GenericDAOImpl<Stock, Long> {
    public StockDAO(Session s) { super(s, Stock.class); }
    public Stock locked(long ingredientId) {
        return session.createQuery("from Stock where ingredient.id=:id", Stock.class)
                .setParameter("id", ingredientId).setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .uniqueResultOptional().orElseThrow(NoSuchElementException::new);
    }
    public List<MouvementStock> reservations(long order) {
        return session.createQuery("""
                from MouvementStock m where m.commande.id=:id and m.type=RESERVATION
                order by m.stock.id
                """, MouvementStock.class).setParameter("id", order).list();
    }
    @Override public List<Stock> findAll() {
        return session.createQuery("from Stock s join fetch s.ingredient order by s.ingredient.nom", Stock.class).list();
    }
}
