package com.restocampus.repositories;

import com.restocampus.models.*;
import java.sql.*;
import java.util.*;

public class ReferenceRepository {
    private final Connection connection;

    public ReferenceRepository(Connection connection) {
        this.connection = connection;
    }

    // Les noms des tables viennent uniquement de cette liste, jamais d'une saisie.
    private String table(Class<?> type) {
        if (type == Categorie.class) return "categorie";
        if (type == Restaurant.class) return "restaurant";
        if (type == Fournisseur.class) return "fournisseur";
        if (type == Ingredient.class) return "ingredient";
        throw new IllegalArgumentException("Référence inconnue");
    }

    private <T extends Reference> T read(Class<T> type, ResultSet rows) throws SQLException {
        String name = rows.getString("nom");
        Reference reference;
        if (type == Categorie.class) {
            reference = new Categorie(name);
        } else if (type == Restaurant.class) {
            reference = new Restaurant(name, rows.getString("adresse"));
        } else if (type == Fournisseur.class) {
            reference = new Fournisseur(name, rows.getString("contact"));
        } else {
            reference = new Ingredient(name, rows.getString("unite"));
        }
        reference.setId(rows.getLong("id"));
        reference.setVersion(rows.getLong("version"));
        return type.cast(reference);
    }

    public <T extends Reference> T require(Class<T> type, long id) throws SQLException {
        String sql = "SELECT * FROM " + table(type) + " WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) throw new NoSuchElementException();
                return read(type, rows);
            }
        }
    }

    public <T extends Reference> List<T> findAll(Class<T> type) throws SQLException {
        List<T> references = new ArrayList<>();
        String sql = "SELECT * FROM " + table(type) + " ORDER BY id";
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                references.add(read(type, rows));
            }
        }
        return references;
    }

    public <T extends Reference> T save(T reference) throws SQLException {
        String sql;
        if (reference instanceof Restaurant) {
            sql = "INSERT INTO restaurant (nom, adresse) VALUES (?, ?) RETURNING id";
        } else if (reference instanceof Fournisseur) {
            sql = "INSERT INTO fournisseur (nom, contact) VALUES (?, ?) RETURNING id";
        } else if (reference instanceof Ingredient) {
            sql = "INSERT INTO ingredient (nom, unite) VALUES (?, ?) RETURNING id";
        } else if (reference instanceof Categorie) {
            sql = "INSERT INTO categorie (nom) VALUES (?) RETURNING id";
        } else {
            throw new IllegalArgumentException("Référence inconnue");
        }
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, reference.getNom());
            if (reference instanceof Restaurant restaurant) statement.setString(2, restaurant.getAdresse());
            if (reference instanceof Fournisseur supplier) statement.setString(2, supplier.getContact());
            if (reference instanceof Ingredient ingredient) statement.setString(2, ingredient.getUnite());
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                reference.setId(rows.getLong("id"));
            }
        }
        return reference;
    }

    public <T extends Reference> T update(T reference) throws SQLException {
        String sql = "UPDATE " + table(reference.getClass()) + " SET nom = ?, version = version + 1";
        if (reference instanceof Restaurant) sql += ", adresse = ?";
        if (reference instanceof Fournisseur) sql += ", contact = ?";
        sql += " WHERE id = ? AND version = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, reference.getNom());
            int index = 2;
            if (reference instanceof Restaurant restaurant) statement.setString(index++, restaurant.getAdresse());
            if (reference instanceof Fournisseur supplier) statement.setString(index++, supplier.getContact());
            statement.setLong(index++, reference.getId());
            statement.setLong(index, reference.getVersion());
            if (statement.executeUpdate() == 0) throw new IllegalStateException("Référence modifiée entre-temps");
            reference.setVersion(reference.getVersion() + 1);
        }
        return reference;
    }

    public void delete(Class<?> type, long id) throws SQLException {
        String sql = "DELETE FROM " + table(type) + " WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            if (statement.executeUpdate() == 0) throw new NoSuchElementException();
        }
    }

    public boolean existsAny(Class<? extends Reference> type, Set<String> names) throws SQLException {
        if (names.isEmpty()) return false;
        String tableName = type == Produit.class ? "produit" : table(type);
        String parameters = String.join(",", Collections.nCopies(names.size(), "?"));
        String sql = "SELECT 1 FROM " + tableName + " WHERE lower(nom) IN (" + parameters + ") LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            for (String name : names) statement.setString(index++, name);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next();
            }
        }
    }

    public boolean categoriesExist(Set<Long> ids) throws SQLException {
        if (ids.isEmpty()) return true;
        String parameters = String.join(",", Collections.nCopies(ids.size(), "?"));
        String sql = "SELECT count(*) FROM categorie WHERE id IN (" + parameters + ")";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            for (long id : ids) statement.setLong(index++, id);
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getInt(1) == ids.size();
            }
        }
    }
}
