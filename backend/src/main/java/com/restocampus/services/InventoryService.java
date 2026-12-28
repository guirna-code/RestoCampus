package com.restocampus.services;

import com.restocampus.database.Transactions;
import com.restocampus.dto.Actor;
import com.restocampus.dto.Inputs.*;
import com.restocampus.dto.Views.Supply;
import com.restocampus.enums.TypeMouvementStock;
import com.restocampus.exceptions.StockInsuffisantException;
import com.restocampus.models.*;
import com.restocampus.repositories.PersonneRepository;
import com.restocampus.repositories.ReferenceRepository;
import com.restocampus.repositories.StockRepository;
import com.restocampus.utils.ViewsMapper;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.util.*;
import static com.restocampus.enums.TypeMouvementStock.*;
import static com.restocampus.enums.Role.*;
import static com.restocampus.utils.Check.*;

public class InventoryService {
    private final Transactions transactions;
    private final Clock clock;

    public InventoryService(Transactions transactions, Clock clock) {
        this.transactions = transactions;
        this.clock = clock;
    }

    public static void validate(IngredientData data) {
        that(data != null);
        text(data.nom());
        text(data.unite(), 20);
        amount(data.quantite(), 3, true);
        amount(data.seuil(), 3, true);
    }

    public static Stock create(Connection connection, IngredientData data) throws SQLException {
        validate(data);
        Ingredient ingredient = new Ingredient(data.nom(), data.unite());
        new ReferenceRepository(connection).save(ingredient);
        Stock stock = new Stock(ingredient, data.quantite(), data.seuil());
        return new StockRepository(connection).save(stock);
    }

    public Supply create(Actor actor, IngredientData data) {
        actor.require(MANAGER);
        return transactions.run(connection -> ViewsMapper.supply(create(connection, data)));
    }

    public Supply edit(Actor actor, long id, IngredientData data) {
        actor.require(MANAGER);
        that(data != null);
        return transactions.run(connection -> {
            StockRepository stocks = new StockRepository(connection);
            Stock stock = stocks.locked(id);
            stock.getIngredient().renommer(text(data.nom()));
            stock.setSeuil(amount(data.seuil(), 3, true));
            new ReferenceRepository(connection).update(stock.getIngredient());
            stocks.update(stock);
            return ViewsMapper.supply(stock);
        });
    }

    public Supply move(Actor actor, Movement movement) {
        actor.require(MANAGER);
        that(movement != null && movement.delta() != null);
        amount(movement.delta().abs(), 3, false);
        return transactions.run(connection -> {
            StockRepository stocks = new StockRepository(connection);
            Stock stock = stocks.locked(movement.ingredientId());
            Fournisseur supplier = null;
            if (movement.fournisseurId() != null) {
                supplier = new ReferenceRepository(connection).require(Fournisseur.class, movement.fournisseurId());
            }
            change(stocks, stock, movement.delta(), null, supplier);
            return ViewsMapper.supply(stock);
        });
    }

    void reserve(Connection connection, Commande order) throws SQLException {
        // On regroupe les besoins et on verrouille les stocks dans le même ordre pour chaque commande.
        Map<Long, BigDecimal> required = new TreeMap<>();
        for (LigneCommande line : order.getLignes()) {
            Recette recipe = line.getProduit().getRecette();
            if (recipe == null) continue;
            for (LigneRecette part : recipe.getLignes()) {
                BigDecimal quantity = part.getQuantite().multiply(BigDecimal.valueOf(line.getQuantite()));
                required.merge(part.getIngredient().getId(), quantity, BigDecimal::add);
            }
        }
        StockRepository stocks = new StockRepository(connection);
        for (var entry : required.entrySet()) {
            Stock stock = stocks.locked(entry.getKey());
            change(stocks, stock, entry.getValue().negate(), order, null);
        }
    }

    void release(Connection connection, Commande order) throws SQLException {
        // La recette peut avoir changé depuis la réservation. On utilise les mouvements d'origine.
        StockRepository stocks = new StockRepository(connection);
        Map<Long, BigDecimal> reservations = stocks.reservations(order.getId());
        for (var entry : reservations.entrySet()) {
            Stock stock = stocks.locked(entry.getKey());
            change(stocks, stock, entry.getValue().negate(), order, null);
        }
    }

    private void change(StockRepository stocks, Stock stock, BigDecimal delta,
                        Commande order, Fournisseur supplier) throws SQLException {
        if (stock.getQuantite().add(delta).signum() < 0) throw new StockInsuffisantException();
        stock.mouvement(delta);
        TypeMouvementStock type;
        if (order == null) {
            type = delta.signum() > 0 ? ENTREE : SORTIE;
        } else {
            type = delta.signum() > 0 ? LIBERATION : RESERVATION;
        }
        stocks.update(stock);
        stocks.saveMovement(new MouvementStock(stock, delta, type, order, supplier, clock.instant()));
    }

    public List<Supply> list(Actor actor, boolean low) {
        actor.require(MANAGER, CHEF, CUISINIER);
        return transactions.run(connection -> new StockRepository(connection).findAll().stream()
                .filter(stock -> !low || stock.isBas())
                .map(ViewsMapper::supply).toList());
    }

    public int shortage(Actor actor, long ingredientId) {
        actor.require(CHEF, CUISINIER);
        return transactions.run(connection -> {
            Ingredient ingredient = new ReferenceRepository(connection).require(Ingredient.class, ingredientId);
            PersonneRepository users = new PersonneRepository(connection);
            List<Manager> managers = users.managers();
            String message = "Rupture signalée par #" + actor.id() + " • " + ingredient.getNom();
            for (Manager manager : managers) {
                users.saveNotification(new Notification(manager, message, clock.instant()));
            }
            return managers.size();
        });
    }
}
