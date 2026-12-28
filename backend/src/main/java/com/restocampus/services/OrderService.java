package com.restocampus.services;

import com.restocampus.database.Transactions;
import com.restocampus.dto.Actor;
import com.restocampus.dto.Inputs.*;
import com.restocampus.dto.PageResponse;
import com.restocampus.dto.Views.Order;
import com.restocampus.enums.StatutCommande;
import com.restocampus.exceptions.*;
import com.restocampus.interfaces.RegleRemise;
import com.restocampus.models.*;
import com.restocampus.repositories.CommandeRepository;
import com.restocampus.repositories.PersonneRepository;
import com.restocampus.repositories.ProduitRepository;
import com.restocampus.utils.ViewsMapper;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.restocampus.enums.Role.*;
import static com.restocampus.enums.StatutCommande.*;
import static com.restocampus.utils.Check.that;

public final class OrderService {
    private final Transactions transactions;
    private final InventoryService inventory;
    private final Clock clock;

    public OrderService(Transactions transactions, InventoryService inventory, Clock clock) {
        this.transactions = transactions;
        this.inventory = inventory;
        this.clock = clock;
    }

    public Order place(Actor actor, OrderData data) {
        actor.require(CLIENT);
        that(data != null && data.menuId() > 0);
        that(data.lignes() != null && !data.lignes().isEmpty() && data.lignes().size() <= 50);
        Map<Long, Integer> cart = new HashMap<>();
        for (Line line : data.lignes()) {
            that(line != null && line.produitId() > 0 && line.quantite() > 0 && line.quantite() <= 100);
            that(!cart.containsKey(line.produitId()));
            cart.put(line.produitId(), line.quantite());
        }
        RegleRemise discount = Discounts.forCode(data.promo());
        return transactions.run(connection -> {
            Client client = new PersonneRepository(connection).requireClient(actor.id());
            if (!client.isActif()) throw new AccesRefuseException();

            // Le prix et la recette viennent du menu du jour.
            Menu menu = new ProduitRepository(connection).requireMenu(data.menuId());
            that(menu.getJour().equals(LocalDate.now(clock)));
            Commande order = new Commande(client, menu.getRestaurant(), clock.instant());
            for (Produit product : menu.getProduits()) {
                if (cart.containsKey(product.getId())) {
                    order.ajouter(product, cart.get(product.getId()));
                }
            }
            if (order.getLignes().size() != cart.size()) throw new ProduitIntrouvableException();
            order.confirmer(discount.calculer(order));
            that(order.getTotal().precision() <= 12);

            // Un manque de stock annule aussi l'insertion de la commande.
            new CommandeRepository(connection).save(order);
            inventory.reserve(connection, order);
            notifyClient(connection, order);
            return ViewsMapper.order(order);
        });
    }

    public PageResponse<Order> list(Actor actor, int page, int size) {
        that(page >= 0 && page <= 100000 && size > 0 && size <= 100);
        return transactions.run(connection -> {
            CommandeRepository repository = new CommandeRepository(connection);
            List<Commande> orders = switch (actor.role()) {
                case CLIENT -> repository.forClient(actor.id(), page, size);
                case CUISINIER -> repository.forKitchen(actor.id(), page, size);
                case CHEF -> repository.forKitchen(null, page, size);
                case MANAGER -> repository.all(page, size);
            };
            return new PageResponse<>(page, size, orders.stream().map(ViewsMapper::order).toList());
        });
    }

    public Order get(Actor actor, long id) {
        return transactions.run(connection -> {
            Commande order = new CommandeRepository(connection).findById(id)
                    .orElseThrow(CommandeIntrouvableException::new);
            switch (actor.role()) {
                case CLIENT -> actor.owner(order.getClient().getId());
                case CUISINIER -> checkAssignment(actor, order);
                case CHEF -> {
                    if (order.getStatut() == EN_ATTENTE_PAIEMENT || order.getStatut() == ANNULEE) {
                        throw new AccesRefuseException();
                    }
                }
                case MANAGER -> { return ViewsMapper.order(order); }
            }
            return ViewsMapper.order(order);
        });
    }

    private void checkAssignment(Actor actor, Commande order) {
        if (order.getCuisinier() == null) throw new AccesRefuseException();
        actor.owner(order.getCuisinier().getId());
    }

    public Order assign(Actor actor, long id, Assignment assignment) {
        actor.require(CHEF);
        that(assignment != null && assignment.cuisinierId() > 0);
        return transactions.run(connection -> {
            CommandeRepository repository = new CommandeRepository(connection);
            Commande order = repository.locked(id);
            Cuisinier cook = new PersonneRepository(connection).requireCook(assignment.cuisinierId());
            order.affecter(cook, assignment.priorite());
            repository.update(order);
            return ViewsMapper.order(order);
        });
    }

    public Order status(Actor actor, long id, StatutCommande next) {
        actor.require(CUISINIER);
        return transactions.run(connection -> {
            Commande order = new CommandeRepository(connection).locked(id);
            checkAssignment(actor, order);
            if (next == EN_PREPARATION) {
                order.commencer();
            } else if (next == PRETE) {
                order.terminer();
            } else {
                throw new ValidationException();
            }
            saveChange(connection, order);
            return ViewsMapper.order(order);
        });
    }

    public Order approve(Actor actor, long id) {
        actor.require(CHEF);
        return transactions.run(connection -> {
            Commande order = new CommandeRepository(connection).locked(id);
            order.valider();
            saveChange(connection, order);
            return ViewsMapper.order(order);
        });
    }

    public Order cancel(Actor actor, long id) {
        actor.require(CLIENT, MANAGER);
        return transactions.run(connection -> {
            Commande order = new CommandeRepository(connection).locked(id);
            if (actor.role() == CLIENT) actor.owner(order.getClient().getId());
            cancel(connection, order);
            return ViewsMapper.order(order);
        });
    }

    void cancel(Connection connection, Commande order) throws SQLException {
        order.annuler();
        inventory.release(connection, order);
        saveChange(connection, order);
    }

    void saveChange(Connection connection, Commande order) throws SQLException {
        new CommandeRepository(connection).update(order);
        notifyClient(connection, order);
    }

    private void notifyClient(Connection connection, Commande order) throws SQLException {
        String message = "Commande #" + order.getId() + " • " + order.getStatut();
        if (order.getStatut() == PRETE && order.isValidee()) {
            message += " • Retrait autorisé";
        }
        Notification notification = new Notification(order.getClient(), message, clock.instant());
        new PersonneRepository(connection).saveNotification(notification);
    }

    public void expire() {
        Instant now = clock.instant();
        List<Long> expiredIds = transactions.run(connection -> new CommandeRepository(connection).expired(now));
        for (long id : expiredIds) {
            transactions.run(connection -> {
                // Un paiement a pu être validé entre la recherche et le verrouillage.
                Commande order = new CommandeRepository(connection).locked(id);
                if (order.getStatut() == EN_ATTENTE_PAIEMENT && !now.isBefore(order.getExpiration())) {
                    cancel(connection, order);
                }
                return null;
            });
        }
    }
}
