package com.restocampus.repositories;

import com.restocampus.enums.StatutCommande;
import com.restocampus.exceptions.CommandeIntrouvableException;
import com.restocampus.models.*;
import java.sql.*;
import java.time.Instant;
import java.util.*;

public final class CommandeRepository {
    private final Connection connection;

    public CommandeRepository(Connection connection) {
        this.connection = connection;
    }

    public Commande save(Commande order) throws SQLException {
        String sql = """
                INSERT INTO commande (client_id, restaurant_id, statut, created_at, expiration, total)
                VALUES (?, ?, ?, ?, ?, ?) RETURNING id
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, order.getClient().getId());
            statement.setLong(2, order.getRestaurant().getId());
            statement.setString(3, order.getStatut().name());
            statement.setTimestamp(4, Timestamp.from(order.getDate()));
            statement.setTimestamp(5, Timestamp.from(order.getExpiration()));
            statement.setBigDecimal(6, order.getTotal());
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                order.setId(result.getLong("id"));
            }
        }
        saveLines(order);
        return order;
    }

    private void saveLines(Commande order) throws SQLException {
        String sql = """
                INSERT INTO ligne_commande (commande_id, produit_id, nom, prix, quantite)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (LigneCommande line : order.getLignes()) {
                statement.setLong(1, order.getId());
                statement.setLong(2, line.getProduit().getId());
                statement.setString(3, line.getNom());
                statement.setBigDecimal(4, line.getPrix());
                statement.setInt(5, line.getQuantite());
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    public void update(Commande order) throws SQLException {
        String sql = """
                UPDATE commande SET statut = ?, cuisinier_id = ?, priorite = ?, validee = ?, version = version + 1
                WHERE id = ? AND version = ?
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, order.getStatut().name());
            if (order.getCuisinier() == null) {
                statement.setNull(2, Types.BIGINT);
            } else {
                statement.setLong(2, order.getCuisinier().getId());
            }
            statement.setInt(3, order.getPriorite());
            statement.setBoolean(4, order.isValidee());
            statement.setLong(5, order.getId());
            statement.setLong(6, order.getVersion());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("La commande a été modifiée", "40001");
            }
            order.setVersion(order.getVersion() + 1);
        }
    }

    public Optional<Commande> findById(long id) throws SQLException {
        return find(id, false);
    }

    public Commande locked(long id) throws SQLException {
        return find(id, true).orElseThrow(CommandeIntrouvableException::new);
    }

    private Optional<Commande> find(long id, boolean lock) throws SQLException {
        String sql = "SELECT * FROM commande WHERE id = ?";
        if (lock) {
            // Le verrou reste actif jusqu'à la fin de la transaction.
            sql += " FOR UPDATE";
        }
        Commande order;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return Optional.empty();
                order = readOrder(result);
            }
        }
        loadLines(List.of(order));
        return Optional.of(order);
    }

    public List<Commande> forClient(long clientId, int page, int size) throws SQLException {
        return page("SELECT * FROM commande WHERE client_id = ? ORDER BY id DESC", clientId, page, size);
    }

    public List<Commande> forKitchen(Long cookId, int page, int size) throws SQLException {
        String sql = "SELECT * FROM commande WHERE statut IN ('PAYEE', 'EN_PREPARATION', 'PRETE')";
        if (cookId != null) sql += " AND cuisinier_id = ?";
        return page(sql + " ORDER BY priorite DESC, created_at, id", cookId, page, size);
    }

    public List<Commande> all(int page, int size) throws SQLException {
        return page("SELECT * FROM commande ORDER BY id DESC", null, page, size);
    }

    private List<Commande> page(String sql, Long userId, int page, int size) throws SQLException {
        List<Commande> orders = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql + " LIMIT ? OFFSET ?")) {
            int position = 1;
            if (userId != null) statement.setLong(position++, userId);
            statement.setInt(position++, size);
            statement.setInt(position, page * size);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    orders.add(readOrder(result));
                }
            }
        }
        loadLines(orders);
        return orders;
    }

    // L'export journalier n'a besoin que des en-têtes de commandes.
    public List<Commande> daily(Instant start, Instant end) throws SQLException {
        String sql = "SELECT * FROM commande WHERE created_at >= ? AND created_at < ? ORDER BY created_at, id";
        List<Commande> orders = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setTimestamp(1, Timestamp.from(start));
            statement.setTimestamp(2, Timestamp.from(end));
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    orders.add(readOrder(result));
                }
            }
        }
        return orders;
    }

    public List<Long> expired(Instant now) throws SQLException {
        String sql = """
                SELECT id FROM commande WHERE statut = 'EN_ATTENTE_PAIEMENT' AND expiration <= ?
                ORDER BY id LIMIT 100
                """;
        List<Long> ids = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setTimestamp(1, Timestamp.from(now));
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    ids.add(result.getLong("id"));
                }
            }
        }
        return ids;
    }

    static Commande readOrder(ResultSet result) throws SQLException {
        // Pour les références de la commande, seuls les identifiants sont nécessaires.
        Client client = new Client();
        client.setId(result.getLong("client_id"));
        Restaurant restaurant = new Restaurant();
        restaurant.setId(result.getLong("restaurant_id"));
        Cuisinier cook = null;
        Long cookId = result.getObject("cuisinier_id", Long.class);
        if (cookId != null) {
            cook = new Cuisinier();
            cook.setId(cookId);
        }
        Commande order = new Commande(client, restaurant, result.getTimestamp("created_at").toInstant(),
                result.getTimestamp("expiration").toInstant(), result.getBigDecimal("total"),
                StatutCommande.valueOf(result.getString("statut")), cook,
                result.getInt("priorite"), result.getBoolean("validee"));
        order.setId(result.getLong("id"));
        order.setVersion(result.getLong("version"));
        return order;
    }

    // Une seule requête pour les lignes de toute la page.
    void loadLines(List<Commande> orders) throws SQLException {
        if (orders.isEmpty()) return;
        Map<Long, Commande> byId = new HashMap<>();
        String parameters = String.join(",", Collections.nCopies(orders.size(), "?"));
        String sql = "SELECT * FROM ligne_commande WHERE commande_id IN (" + parameters + ") ORDER BY id";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int position = 1;
            for (Commande order : orders) {
                statement.setLong(position++, order.getId());
                byId.put(order.getId(), order);
            }
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Produit product = new Produit();
                    product.setId(result.getLong("produit_id"));
                    LigneCommande line = new LigneCommande(product, result.getString("nom"),
                            result.getBigDecimal("prix"), result.getInt("quantite"));
                    line.setId(result.getLong("id"));
                    line.setVersion(result.getLong("version"));
                    byId.get(result.getLong("commande_id")).ajouterLigneEnregistree(line);
                }
            }
        }
    }
}
