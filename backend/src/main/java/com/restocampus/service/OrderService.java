package com.restocampus.service;

import com.restocampus.dao.*;
import com.restocampus.dto.Inputs.*;
import com.restocampus.dto.PageResponse;
import com.restocampus.dto.Views.*;
import com.restocampus.enums.*;
import com.restocampus.exception.*;
import com.restocampus.functional.RegleRemise;
import com.restocampus.mapper.ViewsMapper;
import com.restocampus.model.*;
import com.restocampus.observer.OrderListener;
import com.restocampus.security.Actor;
import java.time.*;
import java.util.*;
import java.util.function.Function;

import static com.restocampus.enums.Role.*;
import static com.restocampus.enums.StatutCommande.*;
import static com.restocampus.util.Check.that;

public final class OrderService {
    private final Transactions tx;
    private final InventoryService inventory;
    private final Clock clock;
    private final Function<String, RegleRemise> discounts;
    private final OrderListener listener;

    public OrderService(Transactions tx, InventoryService inventory, Clock clock,
                        Function<String, RegleRemise> discounts, OrderListener listener) {
        this.tx = tx;
        this.inventory = inventory;
        this.clock = clock;
        this.discounts = discounts;
        this.listener = listener;
    }

    public Order place(Actor actor, OrderData data) {
        actor.require(CLIENT);
        that(data.menuId() > 0 && data.lignes() != null && !data.lignes().isEmpty() && data.lignes().size() <= 50);
        Map<Long, Integer> cart = new HashMap<>();
        for (Line line : data.lignes()) {
            that(line != null && line.produitId() > 0 && line.quantite() > 0 && line.quantite() <= 100);
            that(cart.putIfAbsent(line.produitId(), line.quantite()) == null);
        }
        RegleRemise discount = discounts.apply(data.promo());
        return tx.run(s -> {
            Client client = new ClientDAO(s).require(actor.id());
            if (!client.isActif()) throw new AccesRefuseException();
            Menu menu = new ReferenceDAO(s).of(Menu.class).require(data.menuId());
            that(menu.getJour().equals(LocalDate.now(clock)));
            var products = new ProduitDAO(s).forOrder(menu.getId(), cart.keySet());
            if (products.size() != cart.size()) throw new ProduitIntrouvableException();
            var c = new Commande(client, menu.getRestaurant(), clock.instant());
            products.forEach(p -> c.ajouter(p, cart.get(p.getId())));
            c.confirmer(discount.calculer(c));
            that(c.getTotal().precision() <= 12);
            new CommandeDAO(s).save(c);
            inventory.reserve(s, c);
            listener.onChange(s, c);
            return ViewsMapper.order(c);
        });
    }

    public PageResponse<Order> list(Actor actor, int page, int size) {
        that(page >= 0 && page <= 100000 && size > 0 && size <= 100);
        return tx.run(s -> new PageResponse<>(page, size, new CommandeDAO(s)
                .page(actor.role(), actor.id(), page, size).stream().map(ViewsMapper::order).toList()));
    }

    public Order get(Actor actor, long id) {
        return tx.run(s -> {
            var c = new CommandeDAO(s).findById(id).orElseThrow(CommandeIntrouvableException::new);
            switch (actor.role()) {
                case CLIENT -> actor.owner(c.getClient().getId());
                case CUISINIER -> assigned(actor, c);
                case CHEF -> {
                    if (c.getStatut() == EN_ATTENTE_PAIEMENT || c.getStatut() == ANNULEE)
                        throw new AccesRefuseException();
                }
                case MANAGER -> { return ViewsMapper.order(c); }
            }
            return ViewsMapper.order(c);
        });
    }
    private static void assigned(Actor actor, Commande c) {
        if (c.getCuisinier() == null) throw new AccesRefuseException();
        actor.owner(c.getCuisinier().getId());
    }

    public Order assign(Actor actor, long id, Assignment a) {
        actor.require(CHEF);
        return tx.run(s -> {
            Commande c = new CommandeDAO(s).locked(id);
            c.affecter(new ReferenceDAO(s).of(Cuisinier.class).require(a.cuisinierId()), a.priorite());
            return ViewsMapper.order(c);
        });
    }
    public Order status(Actor actor, long id, StatutCommande next) {
        actor.require(CUISINIER);
        return tx.run(s -> {
            Commande c = new CommandeDAO(s).locked(id);
            assigned(actor, c);
            if (next == EN_PREPARATION) c.commencer();
            else if (next == PRETE) c.terminer();
            else throw new ValidationException();
            listener.onChange(s, c);
            return ViewsMapper.order(c);
        });
    }
    public Order approve(Actor actor, long id) {
        actor.require(CHEF);
        return tx.run(s -> {
            Commande c = new CommandeDAO(s).locked(id);
            c.valider();
            listener.onChange(s, c);
            return ViewsMapper.order(c);
        });
    }
    public Order cancel(Actor actor, long id) {
        actor.require(CLIENT, MANAGER);
        return tx.run(s -> {
            Commande c = new CommandeDAO(s).locked(id);
            if (actor.role() == CLIENT) actor.owner(c.getClient().getId());
            cancel(s, c);
            return ViewsMapper.order(c);
        });
    }
    void cancel(org.hibernate.Session session, Commande c) {
        c.annuler();
        inventory.release(session, c);
        listener.onChange(session, c);
    }

    public void expire() {
        Instant now = clock.instant();
        var ids = tx.run(s -> new CommandeDAO(s).expired(now));
        for (long id : ids) {
            tx.run(s -> {
                Commande c = new CommandeDAO(s).locked(id);
                if (c.getStatut() == EN_ATTENTE_PAIEMENT && !now.isBefore(c.getExpiration())) cancel(s, c);
                return null;
            });
        }
    }
}
