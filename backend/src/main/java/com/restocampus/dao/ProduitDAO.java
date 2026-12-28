package com.restocampus.dao;

import com.restocampus.model.*;
import org.hibernate.Session;
import java.time.LocalDate;
import java.util.*;

public final class ProduitDAO extends GenericDAOImpl<Produit, Long> {
    public ProduitDAO(Session s) { super(s, Produit.class); }
    @Override public List<Produit> findAll() {
        return session.createQuery("from Produit p join fetch p.categorie order by p.nom", Produit.class).list();
    }
    public List<Menu> menus(LocalDate day) {
        return session.createQuery("""
                from Menu m join fetch m.restaurant left join fetch m.produits p
                left join fetch p.categorie where m.jour=:jour order by m.id
                """, Menu.class).setParameter("jour", day).list();
    }
    public List<Produit> forOrder(long menuId, Set<Long> ids) {
        return session.createQuery("""
                select p from Menu m join m.produits p left join fetch p.recette r
                left join fetch r.lignes where m.id=:menu and p.id in :ids
                """, Produit.class).setParameter("menu", menuId).setParameter("ids", ids).list();
    }
}
