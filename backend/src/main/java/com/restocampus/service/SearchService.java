package com.restocampus.service;

import com.restocampus.dao.*;
import com.restocampus.dto.Views.Product;
import com.restocampus.enums.Role;
import com.restocampus.functional.*;
import com.restocampus.mapper.ViewsMapper;
import com.restocampus.model.Produit;
import com.restocampus.security.Actor;
import java.util.*;
import java.util.function.Predicate;

public final class SearchService {
    private final Transactions tx;
    public SearchService(Transactions tx) { this.tx = tx; }

    public List<Product> products(Actor actor, String q, Long categoryId, boolean desc) {
        String term = q.strip().toLowerCase(Locale.ROOT);
        Predicate<Produit> match = p -> (actor.role() == Role.MANAGER || p.isDisponible())
                && p.getNom().toLowerCase(Locale.ROOT).contains(term)
                && (categoryId == null || p.getCategorie().getId().equals(categoryId));
        Comparator<Produit> byPrice = Comparator.comparing(Produit::getPrix);
        return tx.run(s -> new GenericFilter<Produit>().select(new ProduitDAO(s).findAll(), match,
                        desc ? byPrice.reversed() : byPrice)
                .stream().map(ViewsMapper::product).toList());
    }
    public Analytics.Overview recent(Actor actor, java.time.ZoneId zone) {
        actor.require(Role.MANAGER);
        return tx.run(s -> Analytics.summarize(new PaiementDAO(s).recent(), zone));
    }
}
