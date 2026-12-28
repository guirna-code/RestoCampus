package com.restocampus.service;

import com.restocampus.dao.*;
import com.restocampus.dto.Inputs.*;
import com.restocampus.dto.Views.Supply;
import com.restocampus.exception.StockInsuffisantException;
import com.restocampus.mapper.ViewsMapper;
import com.restocampus.model.*;
import com.restocampus.security.Actor;
import org.hibernate.Session;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.*;
import static com.restocampus.enums.TypeMouvementStock.*;
import static com.restocampus.enums.Role.*;
import static com.restocampus.util.Check.*;

public final class InventoryService {
    private final Transactions tx;
    private final Clock clock;
    public InventoryService(Transactions tx, Clock clock) { this.tx = tx; this.clock = clock; }

    public static void validate(IngredientData d) {
        text(d.nom());
        text(d.unite(), 20);
        amount(d.quantite(), 3, true);
        amount(d.seuil(), 3, true);
    }
    public static Stock create(Session s, IngredientData d) {
        validate(d);
        var ingredient = new ReferenceDAO(s).of(Ingredient.class).save(new Ingredient(d.nom(), d.unite()));
        return new StockDAO(s).save(new Stock(ingredient, d.quantite(), d.seuil()));
    }
    public Supply create(Actor actor, IngredientData d) {
        actor.require(MANAGER);
        return tx.run(s -> ViewsMapper.supply(create(s, d)));
    }
    public Supply edit(Actor actor, long id, IngredientData d) {
        actor.require(MANAGER);
        return tx.run(s -> {
            var stock = new StockDAO(s).locked(id);
            stock.getIngredient().renommer(text(d.nom()));
            stock.setSeuil(amount(d.seuil(), 3, true));
            return ViewsMapper.supply(stock);
        });
    }
    public Supply move(Actor actor, Movement m) {
        actor.require(MANAGER);
        that(m.delta() != null);
        amount(m.delta().abs(), 3, false);
        return tx.run(s -> {
            Stock stock = new StockDAO(s).locked(m.ingredientId());
            Fournisseur f = m.fournisseurId() == null ? null
                    : new ReferenceDAO(s).of(Fournisseur.class).require(m.fournisseurId());
            change(s, stock, m.delta(), null, f);
            return ViewsMapper.supply(stock);
        });
    }
    void reserve(Session s, Commande c) {
        // Combine all lines first so every transaction locks each ingredient once in ID order.
        var required = new TreeMap<Long, BigDecimal>();
        for (LigneCommande line : c.getLignes()) {
            Recette r = line.getProduit().getRecette();
            if (r == null) continue; // Packaged items have no kitchen recipe.
            for (LigneRecette part : r.getLignes()) {
                required.merge(part.getIngredient().getId(),
                        part.getQuantite().multiply(BigDecimal.valueOf(line.getQuantite())), BigDecimal::add);
            }
        }
        var dao = new StockDAO(s);
        required.forEach((id, qty) -> change(s, dao.locked(id), qty.negate(), c, null));
    }
    void release(Session s, Commande c) {
        var dao = new StockDAO(s);
        var quantities = new TreeMap<Long, BigDecimal>();
        for (var m : dao.reservations(c.getId()))
            quantities.put(m.getStock().getIngredient().getId(), m.getDelta().negate());
        // Reload locked values even when navigating the ledger initialized a stock proxy.
        quantities.forEach((id, qty) -> {
            Stock st = dao.locked(id);
            s.refresh(st, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
            change(s, st, qty, c, null);
        });
    }
    private void change(Session s, Stock stock, BigDecimal delta, Commande order, Fournisseur supplier) {
        if (stock.getQuantite().add(delta).signum() < 0) throw new StockInsuffisantException();
        stock.mouvement(delta);
        boolean incoming = delta.signum() > 0;
        var type = order == null ? (incoming ? ENTREE : SORTIE) : (incoming ? LIBERATION : RESERVATION);
        s.persist(new MouvementStock(stock, delta, type, order, supplier, clock.instant()));
    }
    public List<Supply> list(Actor actor, boolean low) {
        actor.require(MANAGER, CHEF, CUISINIER);
        return tx.run(s -> new StockDAO(s).findAll().stream().filter(st -> !low || st.isBas())
                .map(ViewsMapper::supply).toList());
    }
    public int shortage(Actor actor, long ingredientId) {
        actor.require(CHEF, CUISINIER);
        return tx.run(s -> {
            var dao = new ReferenceDAO(s);
            var i = dao.of(Ingredient.class).require(ingredientId);
            var managers = dao.managers();
            managers.forEach(manager -> s.persist(new Notification(manager,
                    "Rupture signalée par #" + actor.id() + " • " + i.getNom(), clock.instant())));
            return managers.size();
        });
    }
}
