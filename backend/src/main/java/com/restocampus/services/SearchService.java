package com.restocampus.services;

import com.restocampus.database.Transactions;
import com.restocampus.dto.Actor;
import com.restocampus.dto.Views.Overview;
import com.restocampus.dto.Views.Product;
import com.restocampus.enums.Role;
import com.restocampus.models.Produit;
import com.restocampus.repositories.PaiementRepository;
import com.restocampus.repositories.ProduitRepository;
import com.restocampus.utils.ViewsMapper;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class SearchService {
    private final Transactions transactions;

    public SearchService(Transactions transactions) {
        this.transactions = transactions;
    }

    public List<Product> products(Actor actor, String query, Long categoryId, boolean descending) {
        String term = query.strip().toLowerCase(Locale.ROOT);
        Comparator<Produit> byPrice = Comparator.comparing(Produit::getPrix);
        return transactions.run(connection -> new ProduitRepository(connection).findAll().stream()
                .filter(product -> actor.role() == Role.MANAGER || product.isDisponible())
                .filter(product -> product.getNom().toLowerCase(Locale.ROOT).contains(term))
                .filter(product -> categoryId == null || product.getCategorie().getId().equals(categoryId))
                .sorted(descending ? byPrice.reversed() : byPrice)
                .map(ViewsMapper::product).toList());
    }

    public Overview recent(Actor actor, ZoneId zone) {
        actor.require(Role.MANAGER);
        return transactions.run(connection -> Analytics.summarize(new PaiementRepository(connection).recent(), zone));
    }
}
