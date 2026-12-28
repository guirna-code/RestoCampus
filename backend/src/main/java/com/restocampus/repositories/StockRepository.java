package com.restocampus.repositories;

import com.restocampus.models.Ingredient;
import com.restocampus.models.MouvementStock;
import com.restocampus.models.Stock;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

public class StockRepository {
    private final Connection connection;
    private static final String SELECT_STOCK = """
            SELECT s.id, s.version, s.quantite, s.seuil,
                   i.id AS ingredient_id, i.version AS ingredient_version, i.nom, i.unite
            FROM stock s JOIN ingredient i ON i.id = s.ingredient_id
            """;

    public StockRepository(Connection connection) {
        this.connection = connection;
    }

    private Stock read(ResultSet rows) throws SQLException {
        Ingredient ingredient = new Ingredient(rows.getString("nom"), rows.getString("unite"));
        ingredient.setId(rows.getLong("ingredient_id"));
        ingredient.setVersion(rows.getLong("ingredient_version"));
        Stock stock = new Stock(ingredient, rows.getBigDecimal("quantite"), rows.getBigDecimal("seuil"));
        stock.setId(rows.getLong("id"));
        stock.setVersion(rows.getLong("version"));
        return stock;
    }

    public List<Stock> findAll() throws SQLException {
        List<Stock> stocks = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(SELECT_STOCK + " ORDER BY i.nom");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) stocks.add(read(rows));
        }
        return stocks;
    }

    public Stock locked(long ingredientId) throws SQLException {
        // Le verrou sur le stock est conservé jusqu'à la fin de la transaction.
        String sql = SELECT_STOCK + " WHERE s.ingredient_id = ? FOR UPDATE OF s";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ingredientId);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) throw new NoSuchElementException();
                return read(rows);
            }
        }
    }

    public Stock save(Stock stock) throws SQLException {
        String sql = "INSERT INTO stock (ingredient_id, quantite, seuil) VALUES (?, ?, ?) RETURNING id";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, stock.getIngredient().getId());
            statement.setBigDecimal(2, stock.getQuantite());
            statement.setBigDecimal(3, stock.getSeuil());
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                stock.setId(rows.getLong("id"));
            }
        }
        return stock;
    }

    public void update(Stock stock) throws SQLException {
        String sql = "UPDATE stock SET quantite = ?, seuil = ?, version = version + 1 WHERE id = ? AND version = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBigDecimal(1, stock.getQuantite());
            statement.setBigDecimal(2, stock.getSeuil());
            statement.setLong(3, stock.getId());
            statement.setLong(4, stock.getVersion());
            if (statement.executeUpdate() == 0) throw new IllegalStateException("Stock modifié entre-temps");
            stock.setVersion(stock.getVersion() + 1);
        }
    }

    public void saveMovement(MouvementStock movement) throws SQLException {
        String sql = """
                INSERT INTO mouvement_stock (stock_id, commande_id, fournisseur_id, delta, type, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, movement.getStock().getId());
            statement.setObject(2, movement.getCommande() == null ? null : movement.getCommande().getId(), Types.BIGINT);
            statement.setObject(3, movement.getFournisseur() == null ? null : movement.getFournisseur().getId(), Types.BIGINT);
            statement.setBigDecimal(4, movement.getDelta());
            statement.setString(5, movement.getType().name());
            statement.setTimestamp(6, Timestamp.from(movement.getDate()));
            statement.executeUpdate();
        }
    }

    public Map<Long, BigDecimal> reservations(long orderId) throws SQLException {
        String sql = """
                SELECT s.ingredient_id, sum(m.delta) AS total
                FROM mouvement_stock m JOIN stock s ON s.id = m.stock_id
                WHERE m.commande_id = ? AND m.type = 'RESERVATION'
                GROUP BY s.ingredient_id
                """;
        Map<Long, BigDecimal> quantities = new TreeMap<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    quantities.put(rows.getLong("ingredient_id"), rows.getBigDecimal("total"));
                }
            }
        }
        return quantities;
    }
}
